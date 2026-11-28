package com.tushar.employee_management.auth;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
public record MobileNumberRequest(@NotBlank @Size(max=40) @Pattern(regexp="^\\+?[0-9]{8,15}$") String phoneNumber){}
