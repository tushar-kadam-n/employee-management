package com.tushar.employee_management.employee;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.tushar.employee_management.attendance.AttendanceRepository;
import com.tushar.employee_management.leave.LeaveRequestRepository;
import com.tushar.employee_management.leave.LeaveBalanceRepository;
import com.tushar.employee_management.dto.EmployeeRequestDTO;
import com.tushar.employee_management.dto.EmployeeResponseDTO;

@Service
public class EmployeeService {
    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;
    private final DesignationRepository designationRepository;
    private final AttendanceRepository attendanceRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;

    public EmployeeService(EmployeeRepository employeeRepository, DepartmentRepository departmentRepository, DesignationRepository designationRepository, AttendanceRepository attendanceRepository, LeaveRequestRepository leaveRequestRepository, LeaveBalanceRepository leaveBalanceRepository) {
        this.employeeRepository = employeeRepository;
        this.departmentRepository = departmentRepository;
        this.designationRepository = designationRepository;
        this.attendanceRepository = attendanceRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
    }

    @Transactional(readOnly = true)
    public List<EmployeeResponseDTO> getAllEmployees(String search, Long departmentId, Long designationId, EmploymentStatus status, String sortBy, String direction) {
        String sortable = switch (sortBy == null ? "name" : sortBy) {
            case "dateOfJoining" -> "dateOfJoining";
            case "department" -> "department";
            case "id" -> "id";
            default -> "name";
        };
        Sort sort = "desc".equalsIgnoreCase(direction) ? Sort.by(sortable).descending() : Sort.by(sortable).ascending();
        String query = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        return employeeRepository.findAll(sort).stream()
                .filter(employee -> query.isEmpty() || employee.getName().toLowerCase(Locale.ROOT).contains(query))
                .filter(employee -> departmentId == null || (employee.getDepartmentRecord() != null && departmentId.equals(employee.getDepartmentRecord().getId())))
                .filter(employee -> designationId == null || (employee.getDesignationRecord() != null && designationId.equals(employee.getDesignationRecord().getId())))
                .filter(employee -> status == null || employee.getEmploymentStatus() == status)
                .map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public EmployeeResponseDTO getEmployeeById(Long id) { return toResponse(findEmployee(id)); }

    @Transactional
    public EmployeeResponseDTO createEmployee(EmployeeRequestDTO request) {
        Employee employee = new Employee();
        apply(employee, request);
        return toResponse(employeeRepository.save(employee));
    }

    @Transactional
    public EmployeeResponseDTO updateEmployee(Long id, EmployeeRequestDTO request) {
        Employee employee = findEmployee(id);
        apply(employee, request);
        return toResponse(employeeRepository.save(employee));
    }

    @Transactional
    public EmployeeResponseDTO setEmploymentStatus(Long id, EmploymentStatus status) {
        Employee employee = findEmployee(id);
        employee.setEmploymentStatus(status);
        return toResponse(employeeRepository.save(employee));
    }

    @Transactional
    public void deleteEmployee(Long id) {
        Employee employee=findEmployee(id);
        if (attendanceRepository.existsByEmployee_Id(id) || leaveRequestRepository.existsByEmployee_Id(id) || leaveBalanceRepository.existsByEmployee_Id(id)) throw new BusinessConflictException("Employee has attendance or leave records. Deactivate the employee to preserve those records.");
        employeeRepository.findByReportingManager_Id(id).forEach(report -> report.setReportingManager(null));
        departmentRepository.findByManager_Id(id).forEach(department -> department.setManager(null));
        if (employee.getUserAccount() != null) {
            employee.getUserAccount().setEnabled(false);
            employee.setUserAccount(null);
            employeeRepository.saveAndFlush(employee);
        }
        employeeRepository.delete(employee);
    }

    @Transactional(readOnly = true)
    public List<Employee> getEntities() { return employeeRepository.findAll(); }

    private Employee findEmployee(Long id) {
        return employeeRepository.findById(id).orElseThrow(() -> new EmployeeNotFoundException("Employee not found"));
    }

    private void apply(Employee employee, EmployeeRequestDTO request) {
        String first = trimToNull(request.firstName());
        String last = trimToNull(request.lastName());
        if (first == null && last == null) {
            String[] nameParts = request.name().trim().split("\\s+", 2);
            first = nameParts[0];
            last = nameParts.length > 1 ? nameParts[1] : "";
        } else if (first == null) first = "";
        else if (last == null) last = "";
        employee.setFirstName(first);
        employee.setLastName(last);
        employee.setName((first + " " + last).trim());
        employee.setEmail(trimToNull(request.email()) == null ? null : request.email().trim().toLowerCase(Locale.ROOT));
        employeeRepository.findByEmailIgnoreCase(employee.getEmail() == null ? "" : employee.getEmail())
                .filter(existing -> !existing.getId().equals(employee.getId()))
                .ifPresent(existing -> { throw new BusinessConflictException("An employee with this email already exists"); });
        String phone=trimToNull(request.phoneNumber());
        if(phone!=null){String normalized=phone.replaceAll("\\D","");if(normalized.length()<8||normalized.length()>15)throw new EmployeeValidationException("Phone number must contain 8 to 15 digits");employeeRepository.findAll().stream().filter(existing->!java.util.Objects.equals(existing.getId(),employee.getId())).filter(existing->existing.getPhoneNumber()!=null&&existing.getPhoneNumber().replaceAll("\\D","").equals(normalized)).findFirst().ifPresent(existing->{throw new BusinessConflictException("An employee with this phone number already exists");});}
        if(employee.getUserAccount()!=null&&!java.util.Objects.equals(employee.getPhoneNumber(),phone)){employee.getUserAccount().setMobileVerified(false);employee.getUserAccount().setPhoneNumber(phone);}
        employee.setPhoneNumber(phone);
        employee.setDateOfBirth(request.dateOfBirth());
        employee.setGender(trimToNull(request.gender()));
        employee.setDateOfJoining(request.dateOfJoining());
        employee.setEmploymentType(request.employmentType() == null ? EmploymentType.FULL_TIME : request.employmentType());
        employee.setEmploymentStatus(request.employmentStatus() == null ? (employee.getEmploymentStatus() == null ? EmploymentStatus.ACTIVE : employee.getEmploymentStatus()) : request.employmentStatus());
        employee.setAddress(trimToNull(request.address()));

        Department department = request.departmentId() == null
                ? departmentRepository.findByNameIgnoreCase(request.department().trim()).orElseGet(() -> createDepartment(request.department().trim()))
                : departmentRepository.findById(request.departmentId()).orElseThrow(() -> new EmployeeValidationException("Department not found"));
        employee.setDepartment(department.getName());
        employee.setDepartmentRecord(department);

        Designation designation = request.designationId() == null ? null : designationRepository.findById(request.designationId())
                .orElseThrow(() -> new EmployeeValidationException("Designation not found"));
        if (designation == null && trimToNull(request.designation()) != null) {
            designation = designationRepository.findByNameIgnoreCaseAndDepartment_Id(request.designation().trim(), department.getId()).orElse(null);
        }
        employee.setDesignationRecord(designation);
        if (designation != null && designation.getDepartment() != null && !designation.getDepartment().getId().equals(department.getId())) {
            throw new EmployeeValidationException("Designation belongs to a different department");
        }
        employee.setDesignation(designation == null ? trimToNull(request.designation()) : designation.getName());
        employee.setReportingManager(resolveReportingManager(employee, request.reportingManagerId()));
    }

    private Employee resolveReportingManager(Employee employee, Long managerId) {
        if (managerId == null) return null;
        Employee manager = employeeRepository.findById(managerId)
                .orElseThrow(() -> new ReportingManagerException(org.springframework.http.HttpStatus.NOT_FOUND,
                        "The selected reporting manager was not found."));
        boolean unchangedAssignment = employee.getId() != null
                && employee.getReportingManager() != null
                && employee.getReportingManager().getId().equals(managerId);
        if (manager.getEmploymentStatus() != EmploymentStatus.ACTIVE && !unchangedAssignment) {
            throw new ReportingManagerException(org.springframework.http.HttpStatus.BAD_REQUEST,
                    "The selected reporting manager is inactive. Choose an active employee or clear the manager.");
        }

        java.util.Set<Long> visited = new java.util.HashSet<>();
        Employee ancestor = manager;
        while (ancestor != null) {
            Long ancestorId = ancestor.getId();
            if (employee.getId() != null && employee.getId().equals(ancestorId)) {
                throw new ReportingManagerException(org.springframework.http.HttpStatus.BAD_REQUEST,
                        "This reporting manager assignment would create a circular reporting relationship.");
            }
            if (!visited.add(ancestorId)) {
                throw new ReportingManagerException(org.springframework.http.HttpStatus.BAD_REQUEST,
                        "The selected reporting manager has an invalid circular reporting relationship.");
            }
            ancestor = ancestor.getReportingManager();
        }
        return manager;
    }

    private Department createDepartment(String name) {
        Department department = new Department();
        department.setName(name);
        return departmentRepository.save(department);
    }

    private String trimToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }

    public EmployeeResponseDTO toResponse(Employee employee) {
        Department department = employee.getDepartmentRecord();
        Designation designation = employee.getDesignationRecord();
        Employee manager = employee.getReportingManager();
        String first = employee.getFirstName() == null ? "" : employee.getFirstName();
        String last = employee.getLastName() == null ? "" : employee.getLastName();
        return new EmployeeResponseDTO(employee.getId(), employee.getName(), first, last, employee.getEmail(), employee.getPhoneNumber(), employee.getDateOfBirth(), employee.getGender(), employee.getDateOfJoining(), department == null ? employee.getDepartment() : department.getName(), department == null ? null : department.getId(), designation == null ? employee.getDesignation() : designation.getName(), designation == null ? null : designation.getId(), employee.getEmploymentType(), employee.getEmploymentStatus(), manager == null ? null : manager.getId(), manager == null ? null : manager.getName(), employee.getAddress());
    }
}
