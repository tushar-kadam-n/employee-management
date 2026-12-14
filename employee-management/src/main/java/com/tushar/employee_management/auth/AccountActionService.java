package com.tushar.employee_management.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;
import com.tushar.employee_management.notification.EmailDelivery;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class AccountActionService {
    private static final Logger log=LoggerFactory.getLogger(AccountActionService.class);
    private final UserAccountRepository accounts;
    private final AccountActionTokenRepository tokens;
    private final UserSessionRepository sessions;
    private final SecurityAuditService audit;
    private final PasswordEncoder passwordEncoder;
    private final EmailDelivery email;
    private final String frontendUrl;
    private final long verificationTtl;
    private final long resetTtl;
    private final long setupTtl;
    private final long resendCooldownSeconds;
    private final SecureRandom random = new SecureRandom();

    public AccountActionService(UserAccountRepository accounts, AccountActionTokenRepository tokens,
            UserSessionRepository sessions, SecurityAuditService audit, PasswordEncoder passwordEncoder, EmailDelivery email,
            @Value("${app.frontend.base-url:http://localhost:5173}") String frontendUrl,
            @Value("${app.security.email-verification.ttl-seconds:86400}") long verificationTtl,
            @Value("${app.security.password-reset.ttl-seconds:1800}") long resetTtl,
            @Value("${app.security.account-setup.ttl-seconds:604800}") long setupTtl,
            @Value("${app.security.email-action.cooldown-seconds:60}") long resendCooldownSeconds) {
        this.accounts = accounts; this.tokens = tokens; this.sessions = sessions; this.audit = audit; this.passwordEncoder = passwordEncoder;
        this.email = email; this.frontendUrl = frontendUrl; this.verificationTtl = verificationTtl; this.resetTtl = resetTtl;
        this.setupTtl=setupTtl; this.resendCooldownSeconds=resendCooldownSeconds;
    }

    @Transactional
    public void sendVerification(UserAccount account) {
        if (account.isEmailVerified()) return;
        if (isCoolingDown(account, AccountTokenType.EMAIL_VERIFICATION)) return;
        String token = issue(account, AccountTokenType.EMAIL_VERIFICATION, verificationTtl);
        String link = UriComponentsBuilder.fromUriString(frontendUrl).path("/verify-email").queryParam("token", token).build().toUriString();
        sendSafely(account.getEmail(), "Verify your EMS account", "Open this link to verify your email. It expires in " + Math.max(1,verificationTtl/3600) + " hour(s):\n" + link);
    }

    @Transactional
    public void requestVerification(String rawEmail) {
        UserAccount account = accounts.findByEmailIgnoreCase(rawEmail.trim().toLowerCase(Locale.ROOT)).orElse(null);
        if (account != null && account.isEnabled() && account.isSetupRequired()) sendAccountSetup(account);
        else if (account != null && account.isEnabled() && !account.isEmailVerified()) sendVerification(account);
    }

    @Transactional
    public SetupEmailResult sendAccountSetup(UserAccount requestedAccount) {
        UserAccount account = accounts.lockById(requestedAccount.getId()).orElse(requestedAccount);
        if (!account.isSetupRequired()) return new SetupEmailResult(SetupEmailResult.Status.ALREADY_ACTIVATED, "This account is already activated.");
        if (isCoolingDown(account, AccountTokenType.ACCOUNT_SETUP)) return new SetupEmailResult(SetupEmailResult.Status.THROTTLED, "Please wait before requesting another setup email.");
        String token = issue(account, AccountTokenType.ACCOUNT_SETUP, setupTtl);
        String link = UriComponentsBuilder.fromUriString(frontendUrl).path("/setup-account").queryParam("token", token).build().toUriString();
        boolean sent = sendSafely(account.getEmail(), "Set up your EMS account", "Set your password and activate your account using this link. It expires in " + Math.max(1, setupTtl / 86400) + " day(s):\n" + link);
        return sent
                ? new SetupEmailResult(SetupEmailResult.Status.SENT, "Account setup email sent.")
                : new SetupEmailResult(SetupEmailResult.Status.DELIVERY_FAILED, "The account was created, but its setup email could not be delivered. Retry from account management.");
    }

    @Transactional
    public void setupAccount(String rawToken, String newPassword) {
        validatePassword(newPassword);
        if (rawToken == null || rawToken.isBlank()) throw invalidSetupLink();
        String tokenHash = hash(rawToken);
        AccountActionToken firstRead = tokens.findByTokenHash(tokenHash).orElseThrow(this::invalidSetupLink);
        UserAccount account = accounts.lockById(firstRead.getAccount().getId())
                .orElseThrow(this::invalidSetupLink);
        AccountActionToken token = tokens.findByTokenHashForUpdate(tokenHash).orElseThrow(this::invalidSetupLink);
        if (!token.getAccount().getId().equals(account.getId()) || !isValid(token, AccountTokenType.ACCOUNT_SETUP)) {
            throw invalidSetupLink();
        }
        if (!account.isSetupRequired()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This account is already activated.");
        token.consume(Instant.now());
        account.setPasswordHash(passwordEncoder.encode(newPassword));
        account.setEmailVerified(true);
        account.setSetupRequired(false);
        tokens.findByAccount_IdAndTypeAndConsumedAtIsNull(account.getId(), AccountTokenType.ACCOUNT_SETUP).forEach(other -> other.consume(Instant.now()));
        audit.record("ACCOUNT_ACTIVATED", account.getEmail(), "account:" + account.getId());
    }

    @Transactional
    public void verifyEmail(String rawToken) {
        AccountActionToken token = findValid(rawToken, AccountTokenType.EMAIL_VERIFICATION);
        token.consume(Instant.now());
        token.getAccount().setEmailVerified(true);
        audit.record("EMAIL_VERIFIED", token.getAccount().getEmail(), "account:" + token.getAccount().getId());
    }

    @Transactional
    public void requestPasswordReset(String rawEmail) {
        UserAccount account = accounts.findByEmailIgnoreCase(rawEmail.trim().toLowerCase(Locale.ROOT)).orElse(null);
        if (account == null || !account.isEnabled()) return;
        if (account.isSetupRequired()) { sendAccountSetup(account); return; }
        if (isCoolingDown(account, AccountTokenType.PASSWORD_RESET)) return;
        String token = issue(account, AccountTokenType.PASSWORD_RESET, resetTtl);
        String link = UriComponentsBuilder.fromUriString(frontendUrl).path("/reset-password").queryParam("token", token).build().toUriString();
        sendSafely(account.getEmail(), "Reset your EMS password", "Open this link to set a new password. It expires in " + Math.max(1,resetTtl/60) + " minute(s):\n" + link);
    }

    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        validatePassword(newPassword);
        AccountActionToken token = findValid(rawToken, AccountTokenType.PASSWORD_RESET);
        UserAccount account = token.getAccount();
        account.setPasswordHash(passwordEncoder.encode(newPassword));
        account.invalidateTokens();
        sessions.findByAccount_IdAndRevokedAtIsNull(account.getId()).forEach(session -> session.revoke(Instant.now()));
        tokens.findByAccount_IdAndTypeAndConsumedAtIsNull(account.getId(), AccountTokenType.PASSWORD_RESET)
                .forEach(other -> other.consume(Instant.now()));
        audit.record("PASSWORD_RESET", account.getEmail(), "account:" + account.getId());
    }

    private String issue(UserAccount account, AccountTokenType type, long ttl) {
        Instant now = Instant.now();
        tokens.findByAccount_IdAndTypeAndConsumedAtIsNull(account.getId(), type).forEach(old -> old.consume(now));
        byte[] bytes = new byte[32]; random.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.save(new AccountActionToken(account, type, hash(raw), now.plusSeconds(ttl)));
        return raw;
    }

    private boolean isCoolingDown(UserAccount account, AccountTokenType type) {
        return tokens.findFirstByAccount_IdAndTypeOrderByCreatedAtDesc(account.getId(), type)
                .map(last -> last.getCreatedAt().plusSeconds(resendCooldownSeconds).isAfter(Instant.now())).orElse(false);
    }

    private boolean sendSafely(String to,String subject,String body){
        try { email.send(to,subject,body); return true; }
        catch (RuntimeException exception) {
            log.warn("Account email delivery failed; recipient can request a new message through account management.");
            return false;
        }
    }

    private AccountActionToken findValid(String raw, AccountTokenType type) {
        if (raw == null || raw.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This link is invalid or expired.");
        AccountActionToken token = tokens.findByTokenHash(hash(raw)).orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "This link is invalid or expired or has already been used."));
        if (!isValid(token, type)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This link is invalid or expired or has already been used.");
        }
        return token;
    }

    private boolean isValid(AccountActionToken token, AccountTokenType type) {
        return token.getType() == type && token.getConsumedAt() == null && token.getExpiresAt().isAfter(Instant.now());
    }

    private ResponseStatusException invalidSetupLink() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "This setup link is invalid, expired, or has already been used.");
    }

    private String hash(String raw) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8))); }
        catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    private void validatePassword(String password) {
        if (password == null || password.length() < 12 || password.length() > 72
                || !password.matches(".*[a-z].*") || !password.matches(".*[A-Z].*")
                || !password.matches(".*\\d.*") || !password.matches(".*[^A-Za-z0-9].*")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use 12-72 characters with lowercase, uppercase, a number, and a symbol.");
        }
    }
}
