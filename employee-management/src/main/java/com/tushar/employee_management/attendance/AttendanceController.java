package com.tushar.employee_management.attendance;

import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.tushar.employee_management.dto.AttendanceCheckRequest;
import com.tushar.employee_management.dto.AttendanceResponse;
import com.tushar.employee_management.dto.AttendanceStatusInput;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import com.tushar.employee_management.auth.EmployeeAccessPolicy;

@RestController
public class AttendanceController {
    private final AttendanceService service;
    private final EmployeeAccessPolicy accessPolicy;
    public AttendanceController(AttendanceService service, EmployeeAccessPolicy accessPolicy) { this.service=service; this.accessPolicy=accessPolicy; }
    @PostMapping("/attendance/check-in") @PreAuthorize("hasAnyRole('ADMIN','HR','MANAGER','EMPLOYEE')") @ResponseStatus(HttpStatus.CREATED) public AttendanceResponse checkIn(@Valid @RequestBody AttendanceCheckRequest request, @AuthenticationPrincipal Jwt jwt) { accessPolicy.requireEmployeeAccess(jwt,request.employeeId()); return service.checkIn(request.employeeId()); }
    @PostMapping("/attendance/check-out") @PreAuthorize("hasAnyRole('ADMIN','HR','MANAGER','EMPLOYEE')") public AttendanceResponse checkOut(@Valid @RequestBody AttendanceCheckRequest request, @AuthenticationPrincipal Jwt jwt) { accessPolicy.requireEmployeeAccess(jwt,request.employeeId()); return service.checkOut(request.employeeId()); }
    @PutMapping("/attendance/record") @PreAuthorize("hasAnyRole('ADMIN','HR','MANAGER')") public AttendanceResponse record(@Valid @RequestBody AttendanceStatusInput request, @AuthenticationPrincipal Jwt jwt) { accessPolicy.requireEmployeeAccess(jwt,request.employeeId()); return service.recordStatus(request.employeeId(),request.attendanceDate(),request.status()); }
    @GetMapping("/attendance") @PreAuthorize("hasAnyRole('ADMIN','HR','MANAGER','EMPLOYEE')") public List<AttendanceResponse> daily(@RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate date, @AuthenticationPrincipal Jwt jwt) { return service.daily(date==null?LocalDate.now():date).stream().filter(item -> accessPolicy.canAccessEmployee(jwt,item.employeeId())).toList(); }
    @GetMapping("/attendance/monthly") @PreAuthorize("hasAnyRole('ADMIN','HR','MANAGER','EMPLOYEE')") public List<AttendanceResponse> monthly(@RequestParam(required=false) Long employeeId, @RequestParam int year, @RequestParam int month, @AuthenticationPrincipal Jwt jwt) { if(employeeId!=null) accessPolicy.requireEmployeeAccess(jwt,employeeId); return service.monthly(employeeId,year,month).stream().filter(item -> accessPolicy.canAccessEmployee(jwt,item.employeeId())).toList(); }
}
