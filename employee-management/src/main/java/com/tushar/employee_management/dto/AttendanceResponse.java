package com.tushar.employee_management.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import com.tushar.employee_management.attendance.AttendanceStatus;

public record AttendanceResponse(Long id, Long employeeId, String employeeName, LocalDate attendanceDate, LocalTime checkIn, LocalTime checkOut, AttendanceStatus status) { }
