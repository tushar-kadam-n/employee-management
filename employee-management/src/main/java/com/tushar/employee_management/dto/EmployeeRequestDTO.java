package com.tushar.employee_management.dto;

import java.time.LocalDate;
import com.tushar.employee_management.employee.EmploymentStatus;
import com.tushar.employee_management.employee.EmploymentType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.util.Locale;

public record EmployeeRequestDTO(
        @NotBlank(message = "Employee name cannot be blank") @Size(max = 160) String name,
        @Size(max = 80) String firstName,
        @Size(max = 80) String lastName,
        @Email(message = "Email address is invalid") @Size(max = 254) String email,
        @Pattern(regexp = "^$|^\\+?[0-9() .-]{8,40}$", message = "Phone number is invalid") @Size(max = 40) String phoneNumber,
        @Past(message = "Date of birth must be in the past") LocalDate dateOfBirth,
        @Size(max = 40) String gender,
        @PastOrPresent(message = "Date of joining cannot be in the future") LocalDate dateOfJoining,
        @NotBlank(message = "Department cannot be blank") @Size(max = 120) String department,
        @Positive Long departmentId,
        @Size(max = 120) String designation,
        @Positive Long designationId,
        EmploymentType employmentType,
        EmploymentStatus employmentStatus,
        @Positive Long reportingManagerId,
        @Size(max = 2000) String address) {
    public EmployeeRequestDTO {
        email = email == null || email.isBlank() ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
