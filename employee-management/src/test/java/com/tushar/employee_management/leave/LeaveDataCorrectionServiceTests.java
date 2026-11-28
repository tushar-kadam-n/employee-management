package com.tushar.employee_management.leave;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import com.tushar.employee_management.employee.Employee;

class LeaveDataCorrectionServiceTests {
    @Test void mergesAliasBalancesAndPreservesApprovedHistoryIdempotently() {
        LeaveType canonical = type("Casual Leave", 12);
        LeaveType alias = type("Casual", 12);
        Employee employee = new Employee(42L, "Asha Rao", "Engineering");
        LeaveBalance canonicalBalance = balance(employee, canonical, 2026, 12, 2);
        LeaveBalance duplicateBalance = balance(employee, alias, 2026, 12, 0);
        LeaveRequest approved = request(employee, canonical, LeaveStatus.APPROVED, "Family event");
        LeaveRequest pending = request(employee, alias, LeaveStatus.PENDING, "Planned time off");
        LeaveTypeRepository types = mock(LeaveTypeRepository.class);
        LeaveBalanceRepository balances = mock(LeaveBalanceRepository.class);
        LeaveRequestRepository requests = mock(LeaveRequestRepository.class);
        when(types.findAll()).thenReturn(List.of(canonical, alias));
        when(balances.findAll()).thenReturn(List.of(canonicalBalance, duplicateBalance));
        when(requests.findAll()).thenReturn(List.of(approved, pending));

        new LeaveDataCorrectionService(types, balances, requests).consolidateLegacyTypes();

        assertEquals(canonical, pending.getLeaveType());
        verify(requests).saveAll(List.of(approved, pending));
        verify(balances).deleteAll(List.of(duplicateBalance));
        verify(balances).save(canonicalBalance);
        assertEquals(2, canonicalBalance.getUsed());
        verify(types).delete(alias);
    }

    @Test void refusesToMergeWhenRecordedUsageDoesNotMatchApprovedRequests() {
        LeaveType canonical = type("Casual Leave", 12);
        LeaveType alias = type("Casual", 12);
        Employee employee = new Employee(42L, "Asha Rao", "Engineering");
        LeaveBalance canonicalBalance = balance(employee, canonical, 2026, 12, 1);
        LeaveBalance duplicateBalance = balance(employee, alias, 2026, 12, 0);
        LeaveRequest approved = request(employee, canonical, LeaveStatus.APPROVED, "Family event");
        LeaveTypeRepository types = mock(LeaveTypeRepository.class);
        LeaveBalanceRepository balances = mock(LeaveBalanceRepository.class);
        LeaveRequestRepository requests = mock(LeaveRequestRepository.class);
        when(types.findAll()).thenReturn(List.of(canonical, alias));
        when(balances.findAll()).thenReturn(List.of(canonicalBalance, duplicateBalance));
        when(requests.findAll()).thenReturn(List.of(approved));

        assertThrows(IllegalStateException.class, () ->
                new LeaveDataCorrectionService(types, balances, requests).consolidateLegacyTypes());
    }

    private LeaveType type(String name, double allowance) {
        LeaveType type = new LeaveType();
        type.setName(name);
        type.setAnnualAllowance(allowance);
        return type;
    }

    private LeaveBalance balance(Employee employee, LeaveType type, int year, double entitled, double used) {
        LeaveBalance balance = new LeaveBalance();
        balance.setEmployee(employee);
        balance.setLeaveType(type);
        balance.setLeaveYear(year);
        balance.setEntitled(entitled);
        balance.setUsed(used);
        return balance;
    }

    private LeaveRequest request(Employee employee, LeaveType type, LeaveStatus status, String reason) {
        LeaveRequest request = new LeaveRequest();
        request.setEmployee(employee);
        request.setLeaveType(type);
        request.setStartDate(LocalDate.of(2026, 3, 3));
        request.setEndDate(LocalDate.of(2026, 3, 4));
        request.setReason(reason);
        request.setStatus(status);
        return request;
    }
}
