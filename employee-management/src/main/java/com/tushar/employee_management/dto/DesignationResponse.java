package com.tushar.employee_management.dto;

public record DesignationResponse(Long id, String name, String description, Long departmentId, String departmentName, long employeeCount) { }
