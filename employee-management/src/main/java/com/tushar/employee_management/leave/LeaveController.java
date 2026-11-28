package com.tushar.employee_management.leave;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.tushar.employee_management.dto.LeaveBalanceResponse;
import com.tushar.employee_management.dto.LeaveDecisionInput;
import com.tushar.employee_management.dto.LeaveRequestInput;
import com.tushar.employee_management.dto.LeaveRequestResponse;
import com.tushar.employee_management.dto.LeaveTypeResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import com.tushar.employee_management.auth.EmployeeAccessPolicy;
import com.tushar.employee_management.employee.EmployeeNotFoundException;

@RestController
public class LeaveController {
    private final LeaveService service;
    private final EmployeeAccessPolicy accessPolicy;
    private final LeaveRequestRepository requests;
    public LeaveController(LeaveService service, EmployeeAccessPolicy accessPolicy, LeaveRequestRepository requests) { this.service=service; this.accessPolicy=accessPolicy; this.requests=requests; }
    @GetMapping("/leave/types") @PreAuthorize("hasAnyRole('ADMIN','HR','MANAGER','EMPLOYEE')") public List<LeaveTypeResponse> types() { return service.types(); }
    @GetMapping("/leave/requests") @PreAuthorize("hasAnyRole('ADMIN','HR','MANAGER','EMPLOYEE')") public List<LeaveRequestResponse> requests(@RequestParam(required=false) Long employeeId, @AuthenticationPrincipal Jwt jwt) { if(employeeId!=null) accessPolicy.requireEmployeeAccess(jwt,employeeId); var result=service.requests(employeeId); return result.stream().filter(item -> accessPolicy.canAccessEmployee(jwt,item.employeeId())).toList(); }
    @PostMapping("/leave/requests") @PreAuthorize("hasAnyRole('ADMIN','HR','MANAGER','EMPLOYEE')") @ResponseStatus(HttpStatus.CREATED) public LeaveRequestResponse apply(@Valid @RequestBody LeaveRequestInput input, @AuthenticationPrincipal Jwt jwt) { var role=accessPolicy.role(jwt);if((role==com.tushar.employee_management.auth.UserRole.EMPLOYEE||role==com.tushar.employee_management.auth.UserRole.MANAGER)&&!java.util.Objects.equals(accessPolicy.employeeId(jwt),input.employeeId()))throw new org.springframework.security.access.AccessDeniedException("You may only apply for leave for your own account");accessPolicy.requireEmployeeAccess(jwt,input.employeeId()); return service.apply(input); }
    @PutMapping("/leave/requests/{id}/decision") @PreAuthorize("hasAnyRole('ADMIN','HR','MANAGER')") public LeaveRequestResponse decide(@PathVariable Long id,@Valid @RequestBody LeaveDecisionInput input, @AuthenticationPrincipal Jwt jwt) { var request=requests.findById(id).orElseThrow(() -> new EmployeeNotFoundException("Leave request not found")); accessPolicy.requireEmployeeAccess(jwt,request.getEmployee().getId()); return service.decide(id,input.status(),input.reason()); }
    @org.springframework.web.bind.annotation.DeleteMapping("/leave/requests/{id}") @PreAuthorize("hasAnyRole('ADMIN','HR','MANAGER','EMPLOYEE')") @ResponseStatus(HttpStatus.NO_CONTENT) public void cancel(@PathVariable Long id,@AuthenticationPrincipal Jwt jwt){var request=requests.findById(id).orElseThrow(()->new EmployeeNotFoundException("Leave request not found"));accessPolicy.requireEmployeeAccess(jwt,request.getEmployee().getId());var role=accessPolicy.role(jwt);boolean adminOrHr=role==com.tushar.employee_management.auth.UserRole.ADMIN||role==com.tushar.employee_management.auth.UserRole.HR;service.cancel(id,accessPolicy.employeeId(jwt),adminOrHr);}
    @GetMapping("/leave/balances") @PreAuthorize("hasAnyRole('ADMIN','HR','MANAGER','EMPLOYEE')") public List<LeaveBalanceResponse> balances(@RequestParam Long employeeId,@RequestParam(required=false) Integer year, @AuthenticationPrincipal Jwt jwt) { accessPolicy.requireEmployeeAccess(jwt,employeeId); return service.balances(employeeId,year); }
}
