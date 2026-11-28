package com.tushar.employee_management.designation;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.tushar.employee_management.dto.DesignationRequest;
import com.tushar.employee_management.dto.DesignationResponse;
import com.tushar.employee_management.employee.Department;
import com.tushar.employee_management.employee.DepartmentRepository;
import com.tushar.employee_management.employee.Designation;
import com.tushar.employee_management.employee.DesignationRepository;
import com.tushar.employee_management.employee.EmployeeRepository;
import com.tushar.employee_management.employee.EmployeeNotFoundException;
import com.tushar.employee_management.employee.BusinessConflictException;

@Service
public class DesignationService {
    private final DesignationRepository designations;
    private final DepartmentRepository departments;
    private final EmployeeRepository employees;
    public DesignationService(DesignationRepository designations, DepartmentRepository departments, EmployeeRepository employees) { this.designations = designations; this.departments = departments; this.employees = employees; }
    @Transactional(readOnly = true) public List<DesignationResponse> list() { return designations.findAll().stream().map(this::map).toList(); }
    @Transactional public DesignationResponse create(DesignationRequest request) { checkName(request.name(), request.departmentId(), null); Designation item = new Designation(); apply(item, request); return map(designations.save(item)); }
    @Transactional public DesignationResponse update(Long id, DesignationRequest request) { Designation item = designations.findById(id).orElseThrow(() -> new EmployeeNotFoundException("Designation not found")); checkName(request.name(), request.departmentId(), id); apply(item, request); return map(designations.save(item)); }
    @Transactional public void delete(Long id) { if (!designations.existsById(id)) throw new EmployeeNotFoundException("Designation not found"); if (employees.countByDesignationRecord_Id(id)>0) throw new BusinessConflictException("Designation is assigned to employees and cannot be deleted"); designations.deleteById(id); }
    private void checkName(String name, Long departmentId, Long id) { boolean duplicate=designations.findAll().stream().filter(existing->existing.getName().equalsIgnoreCase(name.trim())).filter(existing->!java.util.Objects.equals(existing.getId(),id)).anyMatch(existing->existing.getDepartment()==null?departmentId==null:departmentId!=null&&existing.getDepartment().getId().equals(departmentId));if(duplicate)throw new BusinessConflictException("Designation already exists for this department"); }
    private void apply(Designation item, DesignationRequest request) { item.setName(request.name().trim()); item.setDescription(request.description()); Department department = request.departmentId()==null ? null : departments.findById(request.departmentId()).orElseThrow(() -> new EmployeeNotFoundException("Department not found")); item.setDepartment(department); }
    private DesignationResponse map(Designation item) { Department department=item.getDepartment(); return new DesignationResponse(item.getId(),item.getName(),item.getDescription(),department==null?null:department.getId(),department==null?null:department.getName(),employees.countByDesignationRecord_Id(item.getId())); }
}
