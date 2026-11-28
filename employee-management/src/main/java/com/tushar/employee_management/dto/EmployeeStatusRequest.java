package com.tushar.employee_management.dto;

import com.tushar.employee_management.employee.EmploymentStatus;
import jakarta.validation.constraints.NotNull;

public record EmployeeStatusRequest(@NotNull EmploymentStatus status) { }
