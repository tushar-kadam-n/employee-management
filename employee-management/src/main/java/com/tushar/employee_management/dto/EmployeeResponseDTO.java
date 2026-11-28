package com.tushar.employee_management.dto;

import java.time.LocalDate;
import com.tushar.employee_management.employee.EmploymentStatus;
import com.tushar.employee_management.employee.EmploymentType;

public record EmployeeResponseDTO(
        Long id,
        String name,
        String firstName,
        String lastName,
        String email,
        String phoneNumber,
        LocalDate dateOfBirth,
        String gender,
        LocalDate dateOfJoining,
        String department,
        Long departmentId,
        String designation,
        Long designationId,
        EmploymentType employmentType,
        EmploymentStatus employmentStatus,
        Long reportingManagerId,
        String reportingManagerName,
        String address) {
}
