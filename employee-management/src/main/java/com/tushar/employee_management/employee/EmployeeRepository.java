package com.tushar.employee_management.employee;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.time.LocalDate;
import java.util.List;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmployeeRepository
        extends JpaRepository<Employee, Long> {
    Optional<Employee> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);
    long countByDepartmentRecord_Id(Long departmentId);
    long countByEmploymentStatus(EmploymentStatus status);
    long countByDesignationRecord_Id(Long designationId);
    long countByDepartmentRecordIsNullAndDepartmentIgnoreCase(String department);
    List<Employee> findTop5ByOrderByDateOfJoiningDesc();
    long countByDateOfJoiningBetween(LocalDate start, LocalDate end);
    List<Employee> findByReportingManager_Id(Long managerId);
    Optional<Employee> findByUserAccount_Id(Long userAccountId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Employee e where e.id = :id")
    Optional<Employee> lockById(@Param("id") Long id);
}
