package com.tushar.employee_management.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Positive;
import java.util.Locale;

public record AccountCreateRequest(
        @NotBlank @Email @Size(max = 190) String email,
        @NotNull UserRole role,
        @Positive Long employeeId,
        @Size(max = 150) String displayName) {
    public AccountCreateRequest {
        if (email != null) email = email.trim().toLowerCase(Locale.ROOT);
    }
}
