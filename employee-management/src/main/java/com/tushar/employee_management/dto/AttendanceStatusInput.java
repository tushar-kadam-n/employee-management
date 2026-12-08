package com.tushar.employee_management.dto;

import java.time.LocalDate;
import com.tushar.employee_management.attendance.AttendanceStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AttendanceStatusInput(@NotNull @Positive Long employeeId, @NotNull LocalDate attendanceDate, @NotNull AttendanceStatus status) { }
