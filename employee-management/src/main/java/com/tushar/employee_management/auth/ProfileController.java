package com.tushar.employee_management.auth;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/profile")
@PreAuthorize("isAuthenticated()")
public class ProfileController {
    private final AuthService authService;

    public ProfileController(AuthService authService) { this.authService = authService; }

    @GetMapping
    public CurrentUserResponse get(@AuthenticationPrincipal Jwt jwt) { return authService.current(jwt.getSubject()); }

    @PutMapping
    public CurrentUserResponse update(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ProfileUpdateRequest request) {
        return authService.updateProfile(jwt.getSubject(), request);
    }
}
