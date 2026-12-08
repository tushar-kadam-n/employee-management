package com.tushar.employee_management.attendance;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import com.tushar.employee_management.employee.BusinessConflictException;
import com.tushar.employee_management.employee.EmployeeValidationException;
import com.tushar.employee_management.employee.EmployeeRepository;

class AttendanceServiceTests {
    @Test void duplicateCheckInIsRejected() {
        AttendanceRepository attendance=mock(AttendanceRepository.class); EmployeeRepository employees=mock(EmployeeRepository.class);
        when(employees.findById(9L)).thenReturn(Optional.of(new com.tushar.employee_management.employee.Employee()));
        Attendance existing=new Attendance(); existing.setCheckIn(LocalTime.NOON);
        when(attendance.findByEmployee_IdAndAttendanceDate(9L,LocalDate.now())).thenReturn(Optional.of(existing));
        AttendanceService service=new AttendanceService(attendance,employees);
        assertThrows(BusinessConflictException.class,()->service.checkIn(9L));
    }

    @Test void checkOutWithoutCheckInIsRejected() {
        AttendanceRepository attendance=mock(AttendanceRepository.class); EmployeeRepository employees=mock(EmployeeRepository.class);
        when(attendance.findByEmployee_IdAndAttendanceDate(9L,LocalDate.now())).thenReturn(Optional.empty());
        AttendanceService service=new AttendanceService(attendance,employees);
        assertThrows(BusinessConflictException.class,()->service.checkOut(9L));
    }

    @Test void monthlyRejectsInvalidMonthAndYearAsClientErrors() {
        AttendanceService service=new AttendanceService(mock(AttendanceRepository.class),mock(EmployeeRepository.class));

        assertThrows(EmployeeValidationException.class,()->service.monthly(null,2026,13));
        assertThrows(EmployeeValidationException.class,()->service.monthly(null,1000000000,1));
    }
}
