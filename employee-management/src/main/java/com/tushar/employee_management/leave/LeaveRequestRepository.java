package com.tushar.employee_management.leave;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {
    boolean existsByEmployee_IdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(Long employeeId, LeaveStatus status, LocalDate end, LocalDate start);
    List<LeaveRequest> findAllByOrderByRequestedAtDesc();
    List<LeaveRequest> findByEmployee_IdOrderByRequestedAtDesc(Long employeeId);
    boolean existsByEmployee_Id(Long employeeId);
    long countByStatus(LeaveStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from LeaveRequest r where r.id = :id")
    Optional<LeaveRequest> lockById(@Param("id") Long id);
}
