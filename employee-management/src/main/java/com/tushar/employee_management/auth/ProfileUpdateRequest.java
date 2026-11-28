package com.tushar.employee_management.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;

public record ProfileUpdateRequest(
        @NotBlank @Size(max = 150) String fullName,
        @Pattern(regexp="^$|^\\+?[0-9() .-]{8,40}$",message="Phone number is invalid") @Size(max = 40) String phoneNumber,
        @Size(max = 2000) String address) {}
