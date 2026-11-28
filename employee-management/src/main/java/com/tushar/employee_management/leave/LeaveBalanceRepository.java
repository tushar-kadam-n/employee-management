package com.tushar.employee_management.leave;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeaveBalanceRepository extends JpaRepository<LeaveBalance, Long> {
    Optional<LeaveBalance> findByEmployee_IdAndLeaveType_IdAndLeaveYear(Long employeeId, Long leaveTypeId, int leaveYear);
    List<LeaveBalance> findByEmployee_IdAndLeaveYear(Long employeeId, int leaveYear);
    boolean existsByEmployee_Id(Long employeeId);
}
