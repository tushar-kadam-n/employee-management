package com.tushar.employee_management.dto;

import java.time.LocalDate;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Positive;

public record LeaveRequestInput(
        @NotNull @Positive Long employeeId,
        @NotNull @Positive Long leaveTypeId,
        @NotNull @FutureOrPresent LocalDate startDate,
        @NotNull @FutureOrPresent LocalDate endDate,
        @NotBlank @Size(max = 2000) String reason) { }
