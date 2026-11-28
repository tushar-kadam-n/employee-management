package com.tushar.employee_management.auth;

import jakarta.validation.constraints.NotNull;

public record AccountRoleRequest(@NotNull UserRole role) {}
