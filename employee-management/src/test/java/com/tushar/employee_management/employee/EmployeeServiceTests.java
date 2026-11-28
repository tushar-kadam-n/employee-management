package com.tushar.employee_management.employee;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import java.util.Optional;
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
        assertThrows(EmployeeValidationException.class, () -> service.updateEmployee(1L, request));
    }
}
