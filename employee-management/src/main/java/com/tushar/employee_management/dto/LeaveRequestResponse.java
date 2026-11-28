package com.tushar.employee_management.dto;

import java.time.LocalDate;
import com.tushar.employee_management.leave.LeaveStatus;

public record LeaveRequestResponse(Long id, Long employeeId, String employeeName, Long leaveTypeId, String leaveType, LocalDate startDate, LocalDate endDate, String reason, LeaveStatus status, LocalDate requestedAt, String decisionReason) { }
