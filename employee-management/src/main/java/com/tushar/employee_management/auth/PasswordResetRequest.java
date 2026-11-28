package com.tushar.employee_management.auth;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
public record PasswordResetRequest(@NotBlank @Size(max=128) String token, @NotBlank @Size(min=12,max=72) String newPassword) {}
