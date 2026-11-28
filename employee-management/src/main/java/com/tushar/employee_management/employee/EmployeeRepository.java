package com.tushar.employee_management.employee;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.time.LocalDate;
import java.util.List;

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
}
