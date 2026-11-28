package com.tushar.employee_management.employee;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DesignationRepository extends JpaRepository<Designation, Long> {
    List<Designation> findByDepartment_Id(Long departmentId);
    Optional<Designation> findByNameIgnoreCaseAndDepartment_Id(String name, Long departmentId);
    boolean existsByNameIgnoreCaseAndDepartment_IdAndIdNot(String name, Long departmentId, Long id);
    long countById(Long id);
    long countByDepartment_Id(Long departmentId);
}
