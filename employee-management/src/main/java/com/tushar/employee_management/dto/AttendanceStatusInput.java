package com.tushar.employee_management.dto;

import java.time.LocalDate;
import com.tushar.employee_management.attendance.AttendanceStatus;
import jakarta.validation.constraints.NotNull;

public record AttendanceStatusInput(@NotNull Long employeeId, @NotNull LocalDate attendanceDate, @NotNull AttendanceStatus status) { }
