package com.tushar.employee_management.auth;

import jakarta.validation.constraints.Positive;

public record AccountEmployeeRequest(@Positive Long employeeId) {}
