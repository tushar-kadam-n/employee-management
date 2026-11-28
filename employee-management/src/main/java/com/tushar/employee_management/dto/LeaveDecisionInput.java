package com.tushar.employee_management.dto;

import com.tushar.employee_management.leave.LeaveStatus;
import jakarta.validation.constraints.NotNull;

public record LeaveDecisionInput(@NotNull LeaveStatus status, String reason) { }
