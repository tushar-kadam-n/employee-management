package com.tushar.employee_management.auth;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;
public record EmailRequest(@NotBlank @Email @Size(max=190) String email) {
    public EmailRequest {
        if (email != null) email = email.trim().toLowerCase(Locale.ROOT);
    }
}
