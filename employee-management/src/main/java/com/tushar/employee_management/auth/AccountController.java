package com.tushar.employee_management.auth;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/accounts")
@PreAuthorize("hasRole('ADMIN')")
public class AccountController {
    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping
    public List<AccountResponse> list() { return accountService.list(); }

    @PostMapping
    @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.CREATED)
    public AccountProvisioningResponse create(@Valid @RequestBody AccountCreateRequest request) { return accountService.create(request); }

    @PostMapping("/{id}/setup-email")
    public ResponseEntity<SetupEmailResult> resendSetupEmail(@PathVariable Long id) {
        SetupEmailResult result = accountService.resendSetupEmail(id);
        HttpStatus status = switch (result.status()) {
            case SENT -> HttpStatus.OK;
            case DELIVERY_FAILED -> HttpStatus.SERVICE_UNAVAILABLE;
            case THROTTLED -> HttpStatus.TOO_MANY_REQUESTS;
            case ALREADY_ACTIVATED -> HttpStatus.CONFLICT;
        };
        return ResponseEntity.status(status).body(result);
    }

    @PatchMapping("/{id}/role")
    public AccountResponse updateRole(@PathVariable Long id, @Valid @RequestBody AccountRoleRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return accountService.updateRole(id, request.role(), accountService.findCurrent(jwt.getSubject()));
    }

    @PatchMapping("/{id}/status")
    public AccountResponse updateStatus(@PathVariable Long id, @Valid @RequestBody AccountStatusRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return accountService.updateStatus(id, request.enabled(), accountService.findCurrent(jwt.getSubject()));
    }

    @PatchMapping("/{id}/employee")
    public AccountResponse updateEmployeeLink(@PathVariable Long id, @Valid @RequestBody AccountEmployeeRequest request) {
        return accountService.updateEmployeeLink(id, request.employeeId());
    }
}
