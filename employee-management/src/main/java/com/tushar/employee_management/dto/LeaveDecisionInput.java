package com.tushar.employee_management.dto;

import com.tushar.employee_management.leave.LeaveStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LeaveDecisionInput(@NotNull LeaveStatus status, @Size(max = 1000) String reason) { }
