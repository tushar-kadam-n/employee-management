package com.tushar.employee_management.employee;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.tushar.employee_management.attendance.AttendanceRepository;
import com.tushar.employee_management.dto.EmployeeRequestDTO;
import com.tushar.employee_management.leave.LeaveRequestRepository;
import com.tushar.employee_management.leave.LeaveBalanceRepository;

class EmployeeServiceTests {
    private EmployeeRepository employees;
    private DepartmentRepository departments;
    private DesignationRepository designations;
    private AttendanceRepository attendance;
    private LeaveRequestRepository leaveRequests;
    private LeaveBalanceRepository leaveBalances;
    private EmployeeService service;

    @BeforeEach void setup() {
        employees=mock(EmployeeRepository.class); departments=mock(DepartmentRepository.class); designations=mock(DesignationRepository.class); attendance=mock(AttendanceRepository.class); leaveRequests=mock(LeaveRequestRepository.class); leaveBalances=mock(LeaveBalanceRepository.class);
        service=new EmployeeService(employees,departments,designations,attendance,leaveRequests,leaveBalances);
    }

    @Test void createsEmployeeAndNormalizesEmail() {
        when(departments.findByNameIgnoreCase("Engineering")).thenReturn(Optional.empty());
        when(departments.save(any())).thenAnswer(call -> { Department d=call.getArgument(0); d.setId(2L); return d; });
        when(employees.findByEmailIgnoreCase("alex@example.com")).thenReturn(Optional.empty());
        when(employees.save(any())).thenAnswer(call -> { Employee e=call.getArgument(0); e.setId(7L); return e; });
        EmployeeRequestDTO request=new EmployeeRequestDTO("Alex Morgan",null,null," Alex@Example.com ",null,null,null,null,"Engineering",null,null,null,null,null,null,null);
        var response=service.createEmployee(request);
        assertEquals(7L,response.id()); assertEquals("Alex",response.firstName()); assertEquals("Morgan",response.lastName()); assertEquals("alex@example.com",response.email()); assertEquals("Engineering",response.department());
    }

    @Test void rejectsDuplicateEmailCaseInsensitively() {
        Employee existing=new Employee(); existing.setId(3L);
        when(employees.findByEmailIgnoreCase("taken@example.com")).thenReturn(Optional.of(existing));
        EmployeeRequestDTO request=new EmployeeRequestDTO("New Person",null,null,"taken@example.com",null,null,null,null,"Sales",null,null,null,null,null,null,null);
        assertThrows(BusinessConflictException.class,()->service.createEmployee(request));
    }

    @Test void refusesPhysicalDeleteWhenHistoryMustBePreserved() {
        Employee employee=new Employee(); employee.setId(4L);
        when(employees.findById(4L)).thenReturn(Optional.of(employee));
        when(attendance.existsByEmployee_Id(4L)).thenReturn(true);
        assertThrows(BusinessConflictException.class,()->service.deleteEmployee(4L));
    }

    @Test void rejectsReportingManagerAssignmentThatWouldCreateACycle() {
        Employee employee = new Employee(); employee.setId(1L);
        Employee proposedManager = new Employee(); proposedManager.setId(2L); proposedManager.setReportingManager(employee);
        when(employees.findById(1L)).thenReturn(Optional.of(employee));
        when(employees.findById(2L)).thenReturn(Optional.of(proposedManager));
        when(employees.findByEmailIgnoreCase("")).thenReturn(Optional.empty());
        Department department = new Department(); department.setId(1L); department.setName("Engineering");
        when(departments.findByNameIgnoreCase("Engineering")).thenReturn(Optional.of(department));
        EmployeeRequestDTO request = new EmployeeRequestDTO("Cycle Example", null, null, null, null, null, null, null,
                "Engineering", null, null, null, null, null, 2L, null);
        ReportingManagerException exception = assertThrows(ReportingManagerException.class,
                () -> service.updateEmployee(1L, request));
        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
    }

    @Test void createsEmployeeWithAnActiveEmployeeManager() {
        Employee manager = employee(3L, "Active Manager", EmploymentStatus.ACTIVE);
        Department department = department();
        when(employees.findById(3L)).thenReturn(Optional.of(manager));
        when(employees.findByEmailIgnoreCase("")).thenReturn(Optional.empty());
        when(departments.findByNameIgnoreCase("Engineering")).thenReturn(Optional.of(department));
        when(employees.save(any())).thenAnswer(call -> { Employee saved = call.getArgument(0); saved.setId(8L); return saved; });

        var response = service.createEmployee(request("New Report", 3L));

        assertEquals(3L, response.reportingManagerId());
        assertEquals("Active Manager", response.reportingManagerName());
    }

    @Test void rejectsMissingAndInactiveManagersWithSpecificStatuses() {
        Department department = department();
        when(departments.findByNameIgnoreCase("Engineering")).thenReturn(Optional.of(department));
        when(employees.findByEmailIgnoreCase("")).thenReturn(Optional.empty());
        when(employees.findById(55L)).thenReturn(Optional.empty());
        Employee inactive = employee(56L, "Inactive Manager", EmploymentStatus.INACTIVE);
        when(employees.findById(56L)).thenReturn(Optional.of(inactive));

        ReportingManagerException missing = assertThrows(ReportingManagerException.class,
                () -> service.createEmployee(request("Missing Manager Report", 55L)));
        ReportingManagerException unavailable = assertThrows(ReportingManagerException.class,
                () -> service.createEmployee(request("Inactive Manager Report", 56L)));

        assertEquals(HttpStatus.NOT_FOUND, missing.getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, unavailable.getStatus());
    }

    @Test void rejectsSelfAndIndirectCircularAssignments() {
        Employee employee = employee(1L, "Employee", EmploymentStatus.ACTIVE);
        Employee manager = employee(2L, "Manager", EmploymentStatus.ACTIVE);
        Employee upperManager = employee(3L, "Upper Manager", EmploymentStatus.ACTIVE);
        manager.setReportingManager(upperManager);
        upperManager.setReportingManager(employee);
        when(employees.findById(1L)).thenReturn(Optional.of(employee));
        when(employees.findById(2L)).thenReturn(Optional.of(manager));
        when(departments.findByNameIgnoreCase("Engineering")).thenReturn(Optional.of(department()));
        when(employees.findByEmailIgnoreCase("")).thenReturn(Optional.empty());

        ReportingManagerException self = assertThrows(ReportingManagerException.class,
                () -> service.updateEmployee(1L, request("Employee", 1L)));
        ReportingManagerException indirect = assertThrows(ReportingManagerException.class,
                () -> service.updateEmployee(1L, request("Employee", 2L)));

        assertEquals(HttpStatus.BAD_REQUEST, self.getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, indirect.getStatus());
    }

    @Test void preservesAnUnchangedInactiveManagerAndDoesNotReassignReportsOnDeactivation() {
        Employee inactiveManager = employee(3L, "Manager", EmploymentStatus.INACTIVE);
        Employee report = employee(4L, "Report", EmploymentStatus.ACTIVE);
        report.setReportingManager(inactiveManager);
        when(employees.findById(4L)).thenReturn(Optional.of(report));
        when(employees.findById(3L)).thenReturn(Optional.of(inactiveManager));
        when(departments.findByNameIgnoreCase("Engineering")).thenReturn(Optional.of(department()));
        when(employees.findByEmailIgnoreCase("")).thenReturn(Optional.empty());
        when(employees.save(any())).thenAnswer(call -> call.getArgument(0));

        var updated = service.updateEmployee(4L, request("Report Updated", 3L));
        service.setEmploymentStatus(3L, EmploymentStatus.INACTIVE);

        assertEquals(3L, updated.reportingManagerId());
        assertEquals(3L, report.getReportingManager().getId());
        assertEquals(EmploymentStatus.INACTIVE, inactiveManager.getEmploymentStatus());
    }

    private EmployeeRequestDTO request(String name, Long managerId) {
        return new EmployeeRequestDTO(name, null, null, null, null, null, null, null,
                "Engineering", null, null, null, null, null, managerId, null);
    }

    private Employee employee(Long id, String name, EmploymentStatus status) {
        Employee employee = new Employee();
        employee.setId(id);
        employee.setName(name);
        employee.setFirstName(name);
        employee.setDepartment("Engineering");
        employee.setEmploymentStatus(status);
        return employee;
    }

    private Department department() {
        Department department = new Department();
        department.setId(1L);
        department.setName("Engineering");
        return department;
    }
}
