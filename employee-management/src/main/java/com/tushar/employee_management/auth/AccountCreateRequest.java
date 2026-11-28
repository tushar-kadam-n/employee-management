package com.tushar.employee_management.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AccountCreateRequest(
        @NotBlank @Email @Size(max = 190) String email,
        @NotBlank @Size(min = 12, max = 72) String password,
        @NotNull UserRole role,
        Long employeeId,
        @Size(max = 150) String displayName) {}
