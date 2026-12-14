package com.tushar.employee_management.auth;

import java.time.LocalDateTime;

public record AccountResponse(Long id, String email, UserRole role, boolean enabled,
        LocalDateTime createdAt, LocalDateTime lastLoginAt, Long employeeId,
        boolean emailVerified, boolean mobileVerified, boolean setupRequired) {}
