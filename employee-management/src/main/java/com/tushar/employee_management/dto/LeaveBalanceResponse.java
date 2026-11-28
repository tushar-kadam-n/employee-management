package com.tushar.employee_management.dto;

public record LeaveBalanceResponse(Long employeeId, Long leaveTypeId, String leaveType, int leaveYear, double entitled, double used, double remaining) { }
