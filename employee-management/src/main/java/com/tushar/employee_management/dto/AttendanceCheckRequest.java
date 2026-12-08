package com.tushar.employee_management.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AttendanceCheckRequest(@NotNull @Positive Long employeeId) { }
