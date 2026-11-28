package com.tushar.employee_management.department;

import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.tushar.employee_management.dto.DepartmentRequest;
import com.tushar.employee_management.dto.DepartmentResponse;
import com.tushar.employee_management.employee.Department;
import com.tushar.employee_management.employee.DepartmentRepository;
import com.tushar.employee_management.employee.Employee;
import com.tushar.employee_management.employee.EmployeeNotFoundException;
import com.tushar.employee_management.employee.EmployeeRepository;
import com.tushar.employee_management.employee.BusinessConflictException;
import com.tushar.employee_management.employee.DesignationRepository;

@Service
public class DepartmentService {
    private final DepartmentRepository departments;
    private final EmployeeRepository employees;
    private final DesignationRepository designations;

    public DepartmentService(DepartmentRepository departments, EmployeeRepository employees, DesignationRepository designations) { this.departments = departments; this.employees = employees; this.designations=designations; }

    @Transactional(readOnly = true)
    public List<DepartmentResponse> list() { return departments.findAll().stream().map(this::map).toList(); }

    @Transactional
    public DepartmentResponse create(DepartmentRequest request) {
        departments.findByNameIgnoreCase(request.name().trim()).ifPresent(existing -> { throw new BusinessConflictException("Department already exists"); });
        Department department = new Department();
        apply(department, request);
        return map(departments.save(department));
    }

    @Transactional
    public DepartmentResponse update(Long id, DepartmentRequest request) {
        Department department = find(id);
        departments.findByNameIgnoreCase(request.name().trim()).filter(existing -> !existing.getId().equals(id)).ifPresent(existing -> { throw new BusinessConflictException("Department already exists"); });
        apply(department, request);
        return map(departments.save(department));
    }

    @Transactional
    public void delete(Long id) {
        Department department = find(id);
        long assigned = employees.countByDepartmentRecord_Id(id) + employees.countByDepartmentRecordIsNullAndDepartmentIgnoreCase(department.getName());
        if (assigned > 0) throw new BusinessConflictException("Department has " + assigned + " assigned employees and cannot be deleted");
        if (designations.countByDepartment_Id(id)>0) throw new BusinessConflictException("Department has designations assigned; remove or reassign them before deleting");
        departments.delete(department);
    }

    private void apply(Department department, DepartmentRequest request) {
        department.setName(request.name().trim());
        department.setDescription(request.description());
        department.setManager(request.managerId() == null ? null : employees.findById(request.managerId()).orElseThrow(() -> new EmployeeNotFoundException("Department manager not found")));
    }
    private Department find(Long id) { return departments.findById(id).orElseThrow(() -> new EmployeeNotFoundException("Department not found")); }
    private DepartmentResponse map(Department department) {
        Employee manager = department.getManager();
        long related = employees.countByDepartmentRecord_Id(department.getId());
        long legacyRelated = employees.countByDepartmentRecordIsNullAndDepartmentIgnoreCase(department.getName());
        return new DepartmentResponse(department.getId(), department.getName(), department.getDescription(), manager == null ? null : manager.getId(), manager == null ? null : manager.getName(), related + legacyRelated);
    }
}
