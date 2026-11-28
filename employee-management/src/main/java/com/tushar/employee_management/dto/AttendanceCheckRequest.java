package com.tushar.employee_management.dto;

import jakarta.validation.constraints.NotNull;

public record AttendanceCheckRequest(@NotNull Long employeeId) { }
