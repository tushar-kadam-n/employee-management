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

    public AccountService(UserAccountRepository accounts, EmployeeRepository employees, PasswordEncoder passwordEncoder, AccountActionService accountActions, UserSessionRepository sessions) {
        this.accounts = accounts;
        this.employees = employees;
        this.passwordEncoder = passwordEncoder;
        this.accountActions = accountActions;
        this.sessions = sessions;
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> list() {
        return accounts.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional
    public AccountResponse create(AccountCreateRequest request) {
        validatePassword(request.password());
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (accounts.existsByEmailIgnoreCase(email)) throw new BusinessConflictException("An account with this email already exists.");
        Employee employee = request.employeeId() == null ? null : employees.findById(request.employeeId())
                .orElseThrow(() -> new EmployeeNotFoundException("Employee not found"));
        if (employee != null && employee.getUserAccount() != null) throw new BusinessConflictException("This employee already has a linked account.");

        UserAccount account = new UserAccount();
        account.setEmail(email);
        account.setDisplayName(request.displayName() == null || request.displayName().isBlank() ? email.substring(0, email.indexOf('@')) : request.displayName().trim());
        account.setPasswordHash(passwordEncoder.encode(request.password()));
        account.setRole(request.role());
        account.setEnabled(true);
        account.setEmailVerified(false);
        account = accounts.save(account);
        if (employee != null) {
            employee.setUserAccount(account);
            employees.save(employee);
        }
        accountActions.sendVerification(account);
        return toResponse(account);
    }

    @Transactional
    public AccountResponse updateRole(Long id, UserRole role, UserAccount currentUser) {
        UserAccount account = accounts.findById(id).orElseThrow(() -> new EmployeeNotFoundException("Account not found"));
        if (account.getId().equals(currentUser.getId()) && account.getRole() != role) throw new AccessDeniedException("You cannot change your own role.");
        if (account.getRole() != role) {
            account.setRole(role);
            invalidateSessions(account);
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
        }
        return toResponse(account);
    }

    @Transactional
    public AccountResponse updateEmployeeLink(Long id, Long employeeId) {
        UserAccount account = accounts.findById(id).orElseThrow(() -> new EmployeeNotFoundException("Account not found"));
        Employee newEmployee = employeeId == null ? null : employees.findById(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException("Employee not found"));
        Employee currentEmployee = employees.findByUserAccount_Id(id).orElse(null);
        if (currentEmployee != null && currentEmployee != newEmployee) currentEmployee.setUserAccount(null);
        if (newEmployee != null) {
            if (newEmployee.getUserAccount() != null && !newEmployee.getUserAccount().getId().equals(id))
                throw new BusinessConflictException("This employee is already linked to another account.");
            newEmployee.setUserAccount(account);
        }
        account.invalidateTokens();
        return toResponse(account);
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
                account.getCreatedAt(), account.getLastLoginAt(), employeeId, account.isEmailVerified(), account.isMobileVerified());
    }

    private void validatePassword(String password) {
        if(password.length()<12||password.length()>72||!password.matches(".*[a-z].*")||!password.matches(".*[A-Z].*")||!password.matches(".*\\d.*")||!password.matches(".*[^A-Za-z0-9].*"))
            throw new com.tushar.employee_management.employee.EmployeeValidationException("Use 12-72 characters with lowercase, uppercase, a number, and a symbol.");
    }
}
