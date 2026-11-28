package com.tushar.employee_management.auth;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.tushar.employee_management.employee.Employee;
import com.tushar.employee_management.employee.EmployeeRepository;

@Service
public class AuthService {
    private final UserAccountRepository accounts;
    private final EmployeeRepository employees;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final long ttlSeconds;
    private final long refreshTtlSeconds;
    private final UserSessionRepository sessions;
    private final LoginAttemptService loginAttempts;
    private final SecurityAuditService audit;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(UserAccountRepository accounts, EmployeeRepository employees, PasswordEncoder passwordEncoder,
            JwtEncoder jwtEncoder, UserSessionRepository sessions, LoginAttemptService loginAttempts, SecurityAuditService audit,
            @Value("${app.security.jwt.ttl-seconds:900}") long ttlSeconds,
            @Value("${app.security.refresh.ttl-seconds:2592000}") long refreshTtlSeconds) {
        this.accounts = accounts;
        this.employees = employees;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.ttlSeconds = ttlSeconds;
        this.refreshTtlSeconds = refreshTtlSeconds;
        this.sessions = sessions;
        this.loginAttempts = loginAttempts;
        this.audit = audit;
    }

    @Transactional
    public AuthenticatedSession login(LoginRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        UserAccount account = accounts.findByEmailIgnoreCase(email).orElse(null);
        if (account == null || !account.isEnabled() || account.isLocked() || !passwordEncoder.matches(request.password(), account.getPasswordHash())) {
            loginAttempts.failed(request.email());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
        }
        loginAttempts.succeeded(account.getId());
        if (!account.isEmailVerified()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Verify your email before signing in.");
        if (account.isSetupRequired()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Set up your account before signing in.");

        account.setLastLoginAt(LocalDateTime.now(ZoneOffset.UTC));
        accounts.save(account);
        Employee employee = employees.findByUserAccount_Id(account.getId()).orElse(null);
        String refreshToken = randomToken();
        sessions.save(new UserSession(account, hashToken(refreshToken), Instant.now().plusSeconds(refreshTtlSeconds)));
        audit.record("LOGIN", account.getEmail(), "account:" + account.getId());
        return new AuthenticatedSession(issueLogin(account, employee), refreshToken);
    }

    @Transactional
    public AuthenticatedSession refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) throw new org.springframework.security.authentication.BadCredentialsException("Refresh session is invalid.");
        UserSession session = sessions.findByRefreshTokenHash(hashToken(refreshToken))
                .orElseThrow(() -> new org.springframework.security.authentication.BadCredentialsException("Refresh session is invalid."));
        Instant now = Instant.now();
        UserAccount account = session.getAccount();
        if (session.getRevokedAt() != null || !session.getExpiresAt().isAfter(now) || !account.isEnabled()) {
            session.revoke(now);
            throw new org.springframework.security.authentication.BadCredentialsException("Refresh session is invalid or expired.");
        }
        String rotatedToken = randomToken();
        session.rotate(hashToken(rotatedToken), now.plusSeconds(refreshTtlSeconds));
        Employee employee = employees.findByUserAccount_Id(account.getId()).orElse(null);
        return new AuthenticatedSession(issueLogin(account, employee), rotatedToken);
    }

    private LoginResponse issueLogin(UserAccount account, Employee employee) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plusSeconds(ttlSeconds);
        JwtClaimsSet.Builder claimBuilder = JwtClaimsSet.builder()
                .issuer("employee-management")
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .subject(account.getEmail())
                .claim("roles", List.of(account.getRole().name()))
                .claim("accountId", account.getId())
                .claim("tokenVersion", account.getTokenVersion());
        if (employee != null) claimBuilder.claim("employeeId", employee.getId());
        JwtClaimsSet claims = claimBuilder.build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).keyId("ems-hs256").build(), claims)).getTokenValue();
        return new LoginResponse(token, "Bearer", ttlSeconds, toCurrentUser(account, employee));
    }

    @Transactional(readOnly = true)
    public CurrentUserResponse current(String email) {
        UserAccount account = accounts.findByEmailIgnoreCase(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        Employee employee = employees.findByUserAccount_Id(account.getId()).orElse(null);
        return toCurrentUser(account, employee);
    }

    @Transactional
    public void changePassword(String email, PasswordChangeRequest request) {
        UserAccount account = accounts.findByEmailIgnoreCase(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (!passwordEncoder.matches(request.currentPassword(), account.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect.");
        }
        if (passwordEncoder.matches(request.newPassword(), account.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a password different from the current one.");
        }
        validateStrongPassword(request.newPassword());
        account.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        account.invalidateTokens();
        revokeAllSessions(account);
        audit.record("PASSWORD_CHANGED", email, "account:" + account.getId());
    }

    @Transactional
    public void logout(String email) {
        UserAccount account = accounts.findByEmailIgnoreCase(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        account.invalidateTokens();
        revokeAllSessions(account);
        audit.record("LOGOUT", email, "account:" + account.getId());
    }

    private void revokeAllSessions(UserAccount account) {
        Instant now = Instant.now();
        sessions.findByAccount_IdAndRevokedAtIsNull(account.getId()).forEach(session -> session.revoke(now));
    }

    private String randomToken() {
        byte[] token = new byte[32]; secureRandom.nextBytes(token);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(token);
    }

    private String hashToken(String token) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8))); }
        catch (java.security.NoSuchAlgorithmException exception) { throw new IllegalStateException(exception); }
    }

    @Transactional
    public CurrentUserResponse updateProfile(String email, ProfileUpdateRequest request) {
        UserAccount account = accounts.findByEmailIgnoreCase(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        Employee employee = employees.findByUserAccount_Id(account.getId()).orElse(null);
        String fullName = request.fullName().trim().replaceAll("\\s+", " ");
        if (employee == null) {
            account.setDisplayName(fullName);
        } else {
            String[] name = fullName.split(" ", 2);
            employee.setFirstName(name[0]);
            employee.setLastName(name.length > 1 ? name[1] : "");
            employee.setName(fullName);
            employee.setAddress(blankToNull(request.address()));
        }
        String phone = blankToNull(request.phoneNumber());
        if(phone!=null){String digits=phone.replaceAll("\\D","");if(digits.length()<8||digits.length()>15)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Phone number must contain 8 to 15 digits");if(employee!=null)employees.findAll().stream().filter(person->!person.getId().equals(employee.getId())).filter(person->person.getPhoneNumber()!=null&&person.getPhoneNumber().replaceAll("\\D","").equals(digits)).findFirst().ifPresent(person->{throw new ResponseStatusException(HttpStatus.CONFLICT,"This phone number is already assigned to an employee.");});}
        if (!java.util.Objects.equals(account.getPhoneNumber(), phone)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use mobile verification to change your phone number. The new number is saved after OTP verification.");
        }
        audit.record("PROFILE_UPDATED", email, "account:" + account.getId());
        return toCurrentUser(account, employee);
    }

    private CurrentUserResponse toCurrentUser(UserAccount account, Employee employee) {
        String name = employee != null ? employee.getName() : account.getDisplayName();
        if (name == null || name.isBlank()) name = account.getEmail().substring(0, account.getEmail().indexOf('@'));
        return new CurrentUserResponse(account.getId(), account.getEmail(), account.getRole(), account.isEnabled(),
                account.getCreatedAt(), account.getLastLoginAt(), employee == null ? null : employee.getId(), name,
                employee == null ? account.getPhoneNumber() : employee.getPhoneNumber(), employee == null ? null : employee.getAddress(),
                employee == null ? null : employee.getDepartment(), employee == null ? null : employee.getDesignation(),
                employee == null ? null : employee.getDateOfJoining(),
                employee == null ? name : employee.getFirstName(), employee == null ? "" : employee.getLastName(),
                account.isEmailVerified(), account.isMobileVerified(), account.getProfileImagePath() == null ? null : "/profile/image",
                employee == null ? null : employee.getDateOfBirth(), employee == null ? null : employee.getGender(),
                employee == null || employee.getReportingManager() == null ? null : employee.getReportingManager().getName());
    }

    private String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private void validateStrongPassword(String value) {
        if (value.length() < 12 || value.length() > 72 || !value.matches(".*[a-z].*") || !value.matches(".*[A-Z].*") || !value.matches(".*\\d.*") || !value.matches(".*[^A-Za-z0-9].*"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use 12-72 characters with lowercase, uppercase, a number, and a symbol.");
    }
}
