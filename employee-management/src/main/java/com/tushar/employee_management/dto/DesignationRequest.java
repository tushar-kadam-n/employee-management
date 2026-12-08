package com.tushar.employee_management.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Positive;

public record DesignationRequest(@NotBlank @Size(max = 120) String name, @Size(max = 500) String description, @Positive Long departmentId) { }
