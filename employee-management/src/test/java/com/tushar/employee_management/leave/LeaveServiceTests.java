package com.tushar.employee_management.leave;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.tushar.employee_management.dto.LeaveRequestInput;
import com.tushar.employee_management.employee.BusinessConflictException;
import com.tushar.employee_management.employee.Employee;
import com.tushar.employee_management.employee.EmployeeRepository;
import com.tushar.employee_management.employee.EmployeeValidationException;

class LeaveServiceTests {
    private LeaveRequestRepository requests;
    private LeaveTypeRepository types;
    private LeaveBalanceRepository balances;
    private EmployeeRepository employees;
    private LeaveService service;
    private Employee employee;
    private LeaveType type;
    private LeaveBalance balance;

    @BeforeEach
    void setUp() {
        requests = mock(LeaveRequestRepository.class);
        types = mock(LeaveTypeRepository.class);
        balances = mock(LeaveBalanceRepository.class);
        employees = mock(EmployeeRepository.class);
        service = new LeaveService(requests, types, balances, employees);
        employee = new Employee(7L, "Employee Seven", "Engineering");
        type = mock(LeaveType.class);
        when(type.getId()).thenReturn(3L);
        when(type.getName()).thenReturn("Annual Leave");
        when(type.getAnnualAllowance()).thenReturn(8d);
        balance = new LeaveBalance();
        balance.setEmployee(employee);
        balance.setLeaveType(type);
        balance.setLeaveYear(2030);
        balance.setEntitled(8);
        balance.setUsed(0);
        when(employees.lockById(7L)).thenReturn(Optional.of(employee));
        when(types.findById(3L)).thenReturn(Optional.of(type));
        when(balances.lockForEmployeeAndTypeAndYear(7L, 3L, 2030)).thenReturn(Optional.of(balance));
        when(requests.save(any(LeaveRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void requestWithinBalanceIsAcceptedAndPendingDoesNotConsumeBalance() {
        var response = service.apply(input("2030-02-01", "2030-02-03"), "employee@example.test");

        assertEquals(LeaveStatus.PENDING, response.status());
        assertEquals(8, balance.getRemaining());
        verify(balances, never()).save(any(LeaveBalance.class));
    }

    @Test
    void requestEqualToAvailableBalanceIsAccepted() {
        balance.setEntitled(3);

        assertEquals(LeaveStatus.PENDING,
                service.apply(input("2030-02-01", "2030-02-03"), "employee@example.test").status());
    }

    @Test
    void requestExceedingAvailableBalanceIsRejectedWithAmounts() {
        balance.setEntitled(2);

        BusinessConflictException exception = assertThrows(BusinessConflictException.class,
                () -> service.apply(input("2030-02-01", "2030-02-03"), "employee@example.test"));

        assertTrue(exception.getMessage().contains("Available: 2 days"));
        assertTrue(exception.getMessage().contains("Requested: 3 days"));
        verify(requests, never()).save(any(LeaveRequest.class));
    }

    @Test
    void reversedDateRangeIsRejected() {
        assertThrows(EmployeeValidationException.class,
                () -> service.apply(input("2030-02-04", "2030-02-03"), "employee@example.test"));
        verify(employees, never()).lockById(7L);
    }

    @Test
    void rejectingRequestDoesNotConsumeBalance() {
        LeaveRequest request = pendingRequest("2030-02-01", "2030-02-03");
        when(requests.lockById(11L)).thenReturn(Optional.of(request));

        service.decide(11L, LeaveStatus.REJECTED, "Dates unavailable", "manager@example.test");

        assertEquals(0, balance.getUsed());
        verify(balances, never()).save(any(LeaveBalance.class));
    }

    @Test
    void approvalDeductsAvailableBalance() {
        LeaveRequest request = pendingRequest("2030-02-01", "2030-02-03");
        when(requests.lockById(12L)).thenReturn(Optional.of(request));

        service.decide(12L, LeaveStatus.APPROVED, null, "manager@example.test");

        assertEquals(3, balance.getUsed());
        assertEquals(5, balance.getRemaining());
        verify(employees).lockById(7L);
    }

    @Test
    void approvalCannotExceedAvailableBalance() {
        balance.setEntitled(2);
        LeaveRequest request = pendingRequest("2030-02-01", "2030-02-03");
        when(requests.lockById(13L)).thenReturn(Optional.of(request));

        assertThrows(BusinessConflictException.class,
                () -> service.decide(13L, LeaveStatus.APPROVED, null, "manager@example.test"));
        assertEquals(0, balance.getUsed());
        assertEquals(LeaveStatus.PENDING, request.getStatus());
    }

    @Test
    void sequentialApprovalsCannotCollectivelyOverdrawBalance() {
        balance.setEntitled(4);
        LeaveRequest first = pendingRequest("2030-02-01", "2030-02-03");
        LeaveRequest second = pendingRequest("2030-02-05", "2030-02-06");
        when(requests.lockById(14L)).thenReturn(Optional.of(first));
        when(requests.lockById(15L)).thenReturn(Optional.of(second));

        service.decide(14L, LeaveStatus.APPROVED, null, "manager@example.test");
        assertThrows(BusinessConflictException.class,
                () -> service.decide(15L, LeaveStatus.APPROVED, null, "manager@example.test"));

        assertEquals(3, balance.getUsed());
        assertEquals(LeaveStatus.PENDING, second.getStatus());
    }

    @Test
    void balanceInitializationLocksEmployeeBeforeCreatingRows() {
        when(types.findAll()).thenReturn(java.util.List.of(type));
        when(balances.findByEmployee_IdAndLeaveType_IdAndLeaveYear(7L, 3L, LocalDate.now().getYear()))
                .thenReturn(Optional.of(balance));

        service.balances(7L, LocalDate.now().getYear());

        verify(employees).lockById(7L);
        verify(employees, never()).findById(7L);
    }

    @Test
    void rejectedDecisionRequiresReasonBeforeReadingRequest() {
        assertThrows(EmployeeValidationException.class,
                () -> service.decide(99L, LeaveStatus.REJECTED, "  ", "manager@example.test"));
        verify(requests, never()).lockById(99L);
    }

    private LeaveRequestInput input(String start, String end) {
        return new LeaveRequestInput(7L, 3L, LocalDate.parse(start), LocalDate.parse(end), "Family event");
    }

    private LeaveRequest pendingRequest(String start, String end) {
        LeaveRequest request = new LeaveRequest();
        request.setEmployee(employee);
        request.setLeaveType(type);
        request.setStartDate(LocalDate.parse(start));
        request.setEndDate(LocalDate.parse(end));
        request.setReason("Family event");
        request.setStatus(LeaveStatus.PENDING);
        return request;
    }
}
