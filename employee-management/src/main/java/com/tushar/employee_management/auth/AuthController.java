package com.tushar.employee_management.auth;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.CookieValue;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/auth")
public class AuthController {
    private final AuthService authService;
    private final boolean secureCookies;
    private final long refreshTtlSeconds;
    private final AccountActionService accountActions;

    public AuthController(AuthService authService, AccountActionService accountActions, @Value("${app.security.cookie.secure:true}") boolean secureCookies,
            @Value("${app.security.refresh.ttl-seconds:2592000}") long refreshTtlSeconds) {
        this.authService = authService; this.accountActions = accountActions; this.secureCookies = secureCookies; this.refreshTtlSeconds = refreshTtlSeconds;
    }

    @PostMapping("/login")
    @Operation(security = {})
    public LoginResponse login(@Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        AuthenticatedSession session = authService.login(request);
        writeRefreshCookie(response, session.refreshToken());
        return session.login();
    }

    @PostMapping("/refresh")
    @Operation(security = {})
    public LoginResponse refresh(@CookieValue(name = "ems_refresh", required = false) String refreshToken, HttpServletResponse response) {
        AuthenticatedSession session = authService.refresh(refreshToken);
        writeRefreshCookie(response, session.refreshToken());
        return session.login();
    }

    @PostMapping("/forgot-password")
    @Operation(security = {})
    public Map<String, String> forgotPassword(@Valid @RequestBody EmailRequest request) {
        accountActions.requestPasswordReset(request.email());
        return Map.of("message", "If an enabled account matches that email, a password reset link has been sent.");
    }

    @PostMapping("/reset-password")
    @Operation(security = {})
    public Map<String, String> resetPassword(@Valid @RequestBody PasswordResetRequest request) {
        accountActions.resetPassword(request.token(), request.newPassword());
        return Map.of("message", "Password reset successfully. Sign in with your new password.");
    }

    @PostMapping("/verification/request")
    @Operation(security = {})
    public Map<String, String> requestVerification(@Valid @RequestBody EmailRequest request) {
        accountActions.requestVerification(request.email());
        return Map.of("message", "If the account requires verification, a verification link has been sent.");
    }

    @PostMapping("/verify-email")
    @Operation(security = {})
    public Map<String, String> verifyEmail(@Valid @RequestBody TokenRequest request) {
        accountActions.verifyEmail(request.token());
        return Map.of("message", "Email address verified. You can now sign in.");
    }

    @PostMapping("/setup-account")
    @Operation(security = {})
    public Map<String, String> setupAccount(@Valid @RequestBody AccountSetupRequest request) {
        accountActions.setupAccount(request.token(), request.newPassword());
        return Map.of("message", "Account activated. You can now sign in with your new password.");
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public CurrentUserResponse current(@AuthenticationPrincipal Jwt jwt) { return authService.current(jwt.getSubject()); }

    @PutMapping("/password")
    @PreAuthorize("isAuthenticated()")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PasswordChangeRequest request) {
        authService.changePassword(jwt.getSubject(), request);
    }

    @PostMapping("/logout")
    @PreAuthorize("isAuthenticated()")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@AuthenticationPrincipal Jwt jwt, HttpServletResponse response) {
        authService.logout(jwt.getSubject());
        clearRefreshCookie(response);
    }

    private void writeRefreshCookie(HttpServletResponse response, String token) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from("ems_refresh", token)
                .httpOnly(true).secure(secureCookies).sameSite("Strict").path("/auth")
                .maxAge(Duration.ofSeconds(refreshTtlSeconds)).build().toString());
    }

    private void clearRefreshCookie(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from("ems_refresh", "")
                .httpOnly(true).secure(secureCookies).sameSite("Strict").path("/auth")
                .maxAge(Duration.ZERO).build().toString());
    }
}
