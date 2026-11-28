package com.tushar.employee_management.employee;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tushar.employee_management.dto.EmployeeRequestDTO;
import com.tushar.employee_management.dto.EmployeeResponseDTO;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PatchMapping;
import com.tushar.employee_management.dto.EmployeeStatusRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.util.List;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import com.tushar.employee_management.auth.EmployeeAccessPolicy;

@RestController
public class EmployeeController {

    private final EmployeeService employeeService;
    private final EmployeeAccessPolicy accessPolicy;

    public EmployeeController(
            EmployeeService employeeService, EmployeeAccessPolicy accessPolicy) {
        this.employeeService = employeeService;
        this.accessPolicy = accessPolicy;
    }

    @GetMapping("/employees")
    public List<EmployeeResponseDTO> getEmployees(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long designationId,
            @RequestParam(required = false) com.tushar.employee_management.employee.EmploymentStatus status,
            @RequestParam(required = false, defaultValue = "name") String sortBy,
            @RequestParam(required = false, defaultValue = "asc") String direction,
            @AuthenticationPrincipal Jwt jwt) {
        var result = employeeService.getAllEmployees(search, departmentId, designationId, status, sortBy, direction);
        var visible = accessPolicy.visibleEmployeeIds(jwt);
        return visible == null ? result : result.stream().filter(employee -> visible.contains(employee.id())).toList();
    }

    @PostMapping("/employees")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    @ResponseStatus(HttpStatus.CREATED)
    public EmployeeResponseDTO createEmployee(
            @Valid @RequestBody EmployeeRequestDTO request) {

        return employeeService.createEmployee(request);
    }

    @GetMapping("/employees/{id}")
    public EmployeeResponseDTO getEmployeeById(
            @PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        accessPolicy.requireEmployeeAccess(jwt, id);
        return employeeService.getEmployeeById(id);
    }

    @DeleteMapping("/employees/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEmployee(
            @PathVariable Long id) {

        employeeService.deleteEmployee(id);

    }

    @PutMapping("/employees/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public EmployeeResponseDTO updateEmployee(
            @PathVariable Long id,
            @Valid @RequestBody EmployeeRequestDTO employee) {
        return employeeService.updateEmployee(id, employee);
    }

    @PatchMapping("/employees/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public EmployeeResponseDTO updateEmploymentStatus(@PathVariable Long id, @jakarta.validation.Valid @RequestBody EmployeeStatusRequest request) {
        return employeeService.setEmploymentStatus(id, request.status());
    }
}
