package com.tushar.employee_management.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProfileUpdateRequest(
        @NotBlank @Size(max = 150) String fullName,
        @Size(max = 40) String phoneNumber,
        @Size(max = 2000) String address) {}
