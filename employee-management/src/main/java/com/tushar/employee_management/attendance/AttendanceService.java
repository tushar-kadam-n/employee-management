package com.tushar.employee_management.attendance;

import java.time.LocalDate;
import java.time.DateTimeException;
import java.time.LocalTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.tushar.employee_management.dto.AttendanceResponse;
import com.tushar.employee_management.employee.BusinessConflictException;
import com.tushar.employee_management.employee.Employee;
import com.tushar.employee_management.employee.EmployeeNotFoundException;
import com.tushar.employee_management.employee.EmployeeRepository;
import com.tushar.employee_management.employee.EmployeeValidationException;

@Service
public class AttendanceService {
    private final AttendanceRepository attendanceRepository;
    private final EmployeeRepository employeeRepository;
    public AttendanceService(AttendanceRepository attendanceRepository, EmployeeRepository employeeRepository) { this.attendanceRepository=attendanceRepository; this.employeeRepository=employeeRepository; }

    @Transactional
    public AttendanceResponse checkIn(Long employeeId) {
        Employee employee = findEmployee(employeeId);
        LocalDate today = LocalDate.now();
        Attendance attendance = attendanceRepository.findByEmployee_IdAndAttendanceDate(employeeId,today).orElseGet(Attendance::new);
        if (attendance.getCheckIn()!=null || attendance.getCheckOut()!=null) throw new BusinessConflictException("Attendance has already been checked in today");
        attendance.setEmployee(employee); attendance.setAttendanceDate(today); attendance.setCheckIn(LocalTime.now()); attendance.setStatus(AttendanceStatus.PRESENT);
        return map(attendanceRepository.save(attendance));
    }

    @Transactional
    public AttendanceResponse checkOut(Long employeeId) {
        Attendance attendance = attendanceRepository.findByEmployee_IdAndAttendanceDate(employeeId,LocalDate.now()).orElseThrow(() -> new BusinessConflictException("Check-in is required before check-out"));
        if (attendance.getCheckIn()==null || attendance.getCheckOut()!=null) throw new BusinessConflictException("Attendance cannot be checked out in its current state");
        attendance.setCheckOut(LocalTime.now()); return map(attendanceRepository.save(attendance));
    }

    @Transactional
    public AttendanceResponse recordStatus(Long employeeId, LocalDate date, AttendanceStatus status) {
        Employee employee = findEmployee(employeeId);
        Attendance attendance = attendanceRepository.findByEmployee_IdAndAttendanceDate(employeeId,date).orElseGet(Attendance::new);
        attendance.setEmployee(employee); attendance.setAttendanceDate(date); attendance.setStatus(status);
        return map(attendanceRepository.save(attendance));
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> daily(LocalDate date) { return attendanceRepository.findByAttendanceDateOrderByCheckInAsc(date).stream().map(this::map).toList(); }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> monthly(Long employeeId, int year, int month) {
        if (month < 1 || month > 12) throw new EmployeeValidationException("Month must be between 1 and 12");
        LocalDate start;
        try {
            start = LocalDate.of(year, month, 1);
        } catch (DateTimeException exception) {
            throw new EmployeeValidationException("Year must be a valid calendar year");
        }
        LocalDate end=start.withDayOfMonth(start.lengthOfMonth());
        return (employeeId==null ? attendanceRepository.findByAttendanceDateBetweenOrderByAttendanceDateDesc(start,end) : attendanceRepository.findByEmployee_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(employeeId,start,end)).stream().map(this::map).toList();
    }

    private Employee findEmployee(Long id) { return employeeRepository.findById(id).orElseThrow(() -> new EmployeeNotFoundException("Employee not found")); }
    private AttendanceResponse map(Attendance item) { Employee employee=item.getEmployee(); return new AttendanceResponse(item.getId(),employee.getId(),employee.getName(),item.getAttendanceDate(),item.getCheckIn(),item.getCheckOut(),item.getStatus()); }
}
