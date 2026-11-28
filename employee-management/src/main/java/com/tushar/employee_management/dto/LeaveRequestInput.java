package com.tushar.employee_management.dto;

import java.time.LocalDate;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LeaveRequestInput(@NotNull Long employeeId, @NotNull Long leaveTypeId, @NotNull LocalDate startDate, @NotNull LocalDate endDate, @NotBlank @Size(max=2000) String reason) { }
