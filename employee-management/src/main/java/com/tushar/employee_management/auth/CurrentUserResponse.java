package com.tushar.employee_management.auth;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record CurrentUserResponse(
        Long id,
        String email,
        UserRole role,
        boolean enabled,
        LocalDateTime createdAt,
        LocalDateTime lastLoginAt,
        Long employeeId,
        String fullName,
        String phoneNumber,
        String address,
        String department,
        String designation,
        LocalDate dateOfJoining,
        String firstName,
        String lastName,
        boolean emailVerified,
        boolean mobileVerified,
        String profileImageUrl,
        LocalDate dateOfBirth,
        String gender,
        String reportingManagerName) {}
