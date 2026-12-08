package com.tushar.employee_management.leave;

import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeaveBalanceRepository extends JpaRepository<LeaveBalance, Long> {
    Optional<LeaveBalance> findByEmployee_IdAndLeaveType_IdAndLeaveYear(Long employeeId, Long leaveTypeId, int leaveYear);
    List<LeaveBalance> findByEmployee_IdAndLeaveYear(Long employeeId, int leaveYear);
    boolean existsByEmployee_Id(Long employeeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from LeaveBalance b where b.employee.id = :employeeId and b.leaveType.id = :leaveTypeId and b.leaveYear = :year")
    Optional<LeaveBalance> lockForEmployeeAndTypeAndYear(
            @Param("employeeId") Long employeeId,
            @Param("leaveTypeId") Long leaveTypeId,
            @Param("year") int year);
}
