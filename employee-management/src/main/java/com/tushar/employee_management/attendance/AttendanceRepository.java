package com.tushar.employee_management.attendance;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {
    Optional<Attendance> findByEmployee_IdAndAttendanceDate(Long employeeId, LocalDate date);
    List<Attendance> findByAttendanceDateOrderByCheckInAsc(LocalDate date);
    List<Attendance> findByEmployee_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(Long employeeId, LocalDate start, LocalDate end);
    List<Attendance> findByAttendanceDateBetweenOrderByAttendanceDateDesc(LocalDate start, LocalDate end);
    boolean existsByEmployee_Id(Long employeeId);
    long countByAttendanceDateAndStatus(LocalDate attendanceDate, AttendanceStatus status);
}
