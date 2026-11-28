package com.tushar.employee_management.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import com.tushar.employee_management.employee.Employee;
import com.tushar.employee_management.employee.EmployeeRepository;

class EmployeeAccessPolicyTests {
    @Test void managerCanSeeOnlyTheirRecursiveReportingHierarchy() {
        EmployeeRepository employees = mock(EmployeeRepository.class);
        Employee directReport = employee(2L);
        Employee indirectReport = employee(3L);
        when(employees.findByReportingManager_Id(1L)).thenReturn(List.of(directReport));
        when(employees.findByReportingManager_Id(2L)).thenReturn(List.of(indirectReport));
        when(employees.findByReportingManager_Id(3L)).thenReturn(List.of());

        EmployeeAccessPolicy policy = new EmployeeAccessPolicy(employees);
        Jwt manager = jwt(UserRole.MANAGER, 1L);
        assertEquals(Set.of(1L, 2L, 3L), policy.visibleEmployeeIds(manager));
        assertTrue(policy.canAccessEmployee(manager, 3L));
        assertFalse(policy.canAccessEmployee(manager, 4L));
    }

    @Test void employeeIsSelfScopedAndHrAndAdminAreOrganizationScoped() {
        EmployeeAccessPolicy policy = new EmployeeAccessPolicy(mock(EmployeeRepository.class));
        Jwt employee = jwt(UserRole.EMPLOYEE, 7L);
        assertEquals(Set.of(7L), policy.visibleEmployeeIds(employee));
        assertFalse(policy.canAccessEmployee(employee, 8L));
        assertNull(policy.visibleEmployeeIds(jwt(UserRole.HR, 7L)));
        assertNull(policy.visibleEmployeeIds(jwt(UserRole.ADMIN, 7L)));
    }

    private Employee employee(long id) { Employee employee = new Employee(); employee.setId(id); return employee; }
    private Jwt jwt(UserRole role, long employeeId) {
        return Jwt.withTokenValue("test-token").header("alg", "none")
                .claim("roles", List.of(role.name())).claim("employeeId", employeeId).build();
    }
}
