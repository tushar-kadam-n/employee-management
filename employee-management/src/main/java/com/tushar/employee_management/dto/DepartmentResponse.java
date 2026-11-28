package com.tushar.employee_management.dto;

public record DepartmentResponse(Long id, String name, String description, Long managerId, String managerName, long employeeCount) { }
