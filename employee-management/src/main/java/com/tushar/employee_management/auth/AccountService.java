package com.tushar.employee_management.auth;

import java.util.List;
import java.util.Locale;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tushar.employee_management.employee.Employee;
import com.tushar.employee_management.employee.BusinessConflictException;
import com.tushar.employee_management.employee.EmployeeNotFoundException;
import com.tushar.employee_management.employee.EmployeeRepository;

@Service
public class AccountService {
    private final UserAccountRepository accounts;
    private final EmployeeRepository employees;
    private final PasswordEncoder passwordEncoder;
    private final AccountActionService accountActions;
    private final UserSessionRepository sessions;
    private final SecurityAuditService audit;

    public AccountService(UserAccountRepository accounts, EmployeeRepository employees, PasswordEncoder passwordEncoder, AccountActionService accountActions, UserSessionRepository sessions, SecurityAuditService audit) {
        this.accounts = accounts;
        this.employees = employees;
        this.passwordEncoder = passwordEncoder;
        this.accountActions = accountActions;
        this.sessions = sessions;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> list() {
        return accounts.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional
    public AccountProvisioningResponse create(AccountCreateRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        Employee employee = request.employeeId() == null ? null : employees.lockById(request.employeeId())
                .orElseThrow(() -> new EmployeeNotFoundException("Employee not found"));
        if (employee == null && (request.role() == UserRole.MANAGER || request.role() == UserRole.EMPLOYEE)) {
            throw new AccountProvisioningException("employeeId", org.springframework.http.HttpStatus.BAD_REQUEST,
                    "A Manager or Employee account must be linked to an employee record.");
        }
        if (employee != null) {
            validateEmployeeEmail(employee, email);
            if (employee.getUserAccount() != null) throw new BusinessConflictException("This employee already has a linked account.");
        }
        if (accounts.existsByEmailIgnoreCase(email)) throw new BusinessConflictException("An account with this email already exists.");

        UserAccount account = new UserAccount();
        account.setEmail(email);
        account.setDisplayName(request.displayName() == null || request.displayName().isBlank() ? email.substring(0, email.indexOf('@')) : request.displayName().trim());
        account.setPasswordHash(passwordEncoder.encode(java.util.UUID.randomUUID().toString() + java.util.UUID.randomUUID()));
        account.setRole(request.role());
        account.setEnabled(true);
        account.setEmailVerified(false);
        account.setSetupRequired(true);
        account = accounts.save(account);
        if (employee != null) {
            employee.setUserAccount(account);
            employees.save(employee);
        }
        SetupEmailResult setupEmail = accountActions.sendAccountSetup(account);
        audit.record("ACCOUNT_CREATED", "admin", "account:" + account.getId());
        return new AccountProvisioningResponse(toResponse(account),
                setupEmail.status() == SetupEmailResult.Status.SENT,
                setupEmail.status() == SetupEmailResult.Status.SENT
                        ? "Account created and setup email sent."
                        : setupEmail.message());
    }

    @Transactional
    public SetupEmailResult resendSetupEmail(Long id) {
        UserAccount account = accounts.lockById(id).orElseThrow(() -> new EmployeeNotFoundException("Account not found"));
        return accountActions.sendAccountSetup(account);
    }

    @Transactional
    public AccountResponse updateRole(Long id, UserRole role, UserAccount currentUser) {
        UserAccount account = accounts.findById(id).orElseThrow(() -> new EmployeeNotFoundException("Account not found"));
        if ((role == UserRole.MANAGER || role == UserRole.EMPLOYEE)
                && employees.findByUserAccount_Id(id).isEmpty()) {
            throw new AccountProvisioningException("role", org.springframework.http.HttpStatus.BAD_REQUEST,
                    "A Manager or Employee account must be linked to an employee record.");
        }
        if (account.getId().equals(currentUser.getId()) && account.getRole() != role) throw new AccessDeniedException("You cannot change your own role.");
        if (account.getRole() != role) {
            account.setRole(role);
            invalidateSessions(account);
            audit.record("ROLE_CHANGED", currentUser.getEmail(), "account:" + account.getId() + ":" + role.name());
        }
        return toResponse(account);
    }

    @Transactional
    public AccountResponse updateStatus(Long id, boolean enabled, UserAccount currentUser) {
        UserAccount account = accounts.findById(id).orElseThrow(() -> new EmployeeNotFoundException("Account not found"));
        if (account.getId().equals(currentUser.getId()) && !enabled) throw new AccessDeniedException("You cannot disable your own account.");
        if (account.isEnabled() != enabled) {
            account.setEnabled(enabled);
            invalidateSessions(account);
            audit.record(enabled ? "ACCOUNT_ENABLED" : "ACCOUNT_DISABLED", currentUser.getEmail(), "account:" + account.getId());
        }
        return toResponse(account);
    }

    @Transactional
    public AccountResponse updateEmployeeLink(Long id, Long employeeId) {
        UserAccount account = accounts.lockById(id).orElseThrow(() -> new EmployeeNotFoundException("Account not found"));
        if (employeeId == null && (account.getRole() == UserRole.MANAGER || account.getRole() == UserRole.EMPLOYEE)) {
            throw new AccountProvisioningException("employeeId", org.springframework.http.HttpStatus.BAD_REQUEST,
                    "A Manager or Employee account must remain linked to an employee record.");
        }
        Employee newEmployee = employeeId == null ? null : employees.lockById(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException("Employee not found"));
        Employee currentEmployee = employees.findByUserAccount_Id(id).orElse(null);
        if (newEmployee != null) {
            if (currentEmployee != null && !currentEmployee.getId().equals(newEmployee.getId()))
                throw new BusinessConflictException("This account is already linked to another employee.");
            validateEmployeeEmail(newEmployee, account.getEmail().trim().toLowerCase(Locale.ROOT));
        }
        if (currentEmployee != null && (newEmployee == null || !currentEmployee.getId().equals(newEmployee.getId()))) currentEmployee.setUserAccount(null);
        if (newEmployee != null) {
            if (newEmployee.getUserAccount() != null && !newEmployee.getUserAccount().getId().equals(id))
                throw new BusinessConflictException("This employee is already linked to another account.");
            newEmployee.setUserAccount(account);
        }
        account.invalidateTokens();
        return toResponse(account);
    }

    private void validateEmployeeEmail(Employee employee, String accountEmail) {
        String registeredEmail = employee.getEmail();
        if (registeredEmail == null || registeredEmail.isBlank()) throw new AccountProvisioningException("email", org.springframework.http.HttpStatus.BAD_REQUEST, "The selected employee does not have a registered email address.");
        if (!registeredEmail.trim().equalsIgnoreCase(accountEmail)) {
            throw new AccountProvisioningException("email", org.springframework.http.HttpStatus.BAD_REQUEST, "Account email must match the selected employee's registered email address.");
        }
    }

    private void invalidateSessions(UserAccount account) {
        account.invalidateTokens();
        var now = java.time.Instant.now();
        sessions.findByAccount_IdAndRevokedAtIsNull(account.getId()).forEach(session -> session.revoke(now));
    }

    @Transactional(readOnly = true)
    public UserAccount findCurrent(String email) {
        return accounts.findByEmailIgnoreCase(email).orElseThrow(() -> new EmployeeNotFoundException("Account not found"));
    }

    private AccountResponse toResponse(UserAccount account) {
        Long employeeId = employees.findByUserAccount_Id(account.getId()).map(Employee::getId).orElse(null);
        return new AccountResponse(account.getId(), account.getEmail(), account.getRole(), account.isEnabled(),
                account.getCreatedAt(), account.getLastLoginAt(), employeeId, account.isEmailVerified(), account.isMobileVerified(), account.isSetupRequired());
    }

}
