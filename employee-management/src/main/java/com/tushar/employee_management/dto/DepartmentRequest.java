package com.tushar.employee_management.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DepartmentRequest(@NotBlank @Size(max = 120) String name, @Size(max = 500) String description, Long managerId) { }
