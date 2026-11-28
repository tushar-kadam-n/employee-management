package com.tushar.employee_management.auth;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import com.tushar.employee_management.employee.EmployeeRepository;

@Service
public class EmployeeAccessPolicy {
    private final EmployeeRepository employees;

    public EmployeeAccessPolicy(EmployeeRepository employees) { this.employees = employees; }

    public UserRole role(Jwt jwt) {
        Object raw = jwt.getClaim("roles");
        String value = raw instanceof String string ? string : null;
        if (raw instanceof java.util.List<?> roles && !roles.isEmpty() && roles.get(0) instanceof String first) value = first;
        if (value == null) throw new AccessDeniedException("Token does not contain an application role.");
        return UserRole.valueOf(value);
    }

    public Long employeeId(Jwt jwt) {
        Object id = jwt.getClaim("employeeId");
        return id instanceof Number number ? number.longValue() : null;
    }

    public boolean isGlobalHr(Jwt jwt) {
        UserRole role = role(jwt);
        return role == UserRole.ADMIN || role == UserRole.HR;
    }

    public Set<Long> visibleEmployeeIds(Jwt jwt) {
        if (isGlobalHr(jwt)) return null;
        Long ownId = employeeId(jwt);
        if (ownId == null) return Set.of();
        Set<Long> visible = new HashSet<>();
        visible.add(ownId);
        if (role(jwt) == UserRole.MANAGER) {
            ArrayDeque<Long> pending = new ArrayDeque<>();
            pending.add(ownId);
            while (!pending.isEmpty()) {
                for (var report : employees.findByReportingManager_Id(pending.removeFirst())) {
                    if (visible.add(report.getId())) pending.addLast(report.getId());
                }
            }
        }
        return visible;
    }

    public boolean canAccessEmployee(Jwt jwt, Long employeeId) {
        Set<Long> visible = visibleEmployeeIds(jwt);
        return visible == null || visible.contains(employeeId);
    }

    public void requireEmployeeAccess(Jwt jwt, Long employeeId) {
        if (!canAccessEmployee(jwt, employeeId)) throw new AccessDeniedException("You cannot access this employee's records.");
    }
}
