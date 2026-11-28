package com.tushar.employee_management.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;
import com.tushar.employee_management.employee.Employee;
import com.tushar.employee_management.employee.EmployeeRepository;

class DevelopmentAccountInitializerTests {
    @Test
    void existingAccountIsActivatedWithoutChangingItsPasswordRoleOrEmployeeRelationship() {
        TransactionTemplate transactions = mock(TransactionTemplate.class);
        EmployeeRepository employees = mock(EmployeeRepository.class);
        UserAccountRepository accounts = mock(UserAccountRepository.class);
        UserSessionRepository sessions = mock(UserSessionRepository.class);
        Employee manager = new Employee();
        manager.setId(50L);
        manager.setName("Existing Manager");
        Employee employee = employee(107L, "Kabir Nair", "kabir.nair@northstar.example.test");
        employee.setReportingManager(manager);
        UserAccount account = mock(UserAccount.class);
        UserSession activeSession = mock(UserSession.class);
        employee.setUserAccount(account);
        when(account.getId()).thenReturn(5L);
        when(account.getEmail()).thenReturn(employee.getEmail());
        when(account.getRole()).thenReturn(UserRole.EMPLOYEE);
        when(account.isEnabled()).thenReturn(true);
        when(account.isEmailVerified()).thenReturn(false);
        when(account.isSetupRequired()).thenReturn(true);
        when(employees.findAll()).thenReturn(List.of(employee));
        when(sessions.findByAccount_IdAndRevokedAtIsNull(5L)).thenReturn(List.of(activeSession));
        runTransactionsImmediately(transactions);

        initializer(transactions, employees, accounts, sessions, new BCryptPasswordEncoder(4), "", "false")
                .run(new DefaultApplicationArguments());

        verify(account).setEnabled(true);
        verify(account).setEmailVerified(true);
        verify(account).setSetupRequired(false);
        verify(account, never()).setPasswordHash(anyString());
        verify(account, never()).setRole(any());
        verify(account).invalidateTokens();
        verify(activeSession).revoke(any());
        verify(accounts).save(account);
        assertSame(manager, employee.getReportingManager());
        assertSame(account, employee.getUserAccount());
    }

    @Test
    void missingAccountIsProvisionedForRegisteredEmailInReadyDevelopmentState() {
        TransactionTemplate transactions = mock(TransactionTemplate.class);
        EmployeeRepository employees = mock(EmployeeRepository.class);
        UserAccountRepository accounts = mock(UserAccountRepository.class);
        UserSessionRepository sessions = mock(UserSessionRepository.class);
        Employee employee = employee(108L, "Ananya Kulkarni", "ananya.kulkarni@northstar.example.test");
        when(employees.findAll()).thenReturn(List.of(employee));
        when(accounts.findByEmailIgnoreCase(employee.getEmail())).thenReturn(Optional.empty());
        when(accounts.save(any(UserAccount.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(employees.findByReportingManager_Id(employee.getId())).thenReturn(List.of());
        runTransactionsImmediately(transactions);

        initializer(transactions, employees, accounts, sessions, new BCryptPasswordEncoder(4), "", "false")
                .run(new DefaultApplicationArguments());

        UserAccount created = employee.getUserAccount();
        assertNotNull(created);
        assertEquals(employee.getEmail(), created.getEmail());
        assertEquals(UserRole.EMPLOYEE, created.getRole());
        assertTrue(created.isEnabled());
        assertTrue(created.isEmailVerified());
        assertFalse(created.isSetupRequired());
        assertNotNull(created.getPasswordHash());
        verify(employees).save(employee);
        verify(sessions, never()).findByAccount_IdAndRevokedAtIsNull(any());
    }

    @Test
    void resetRequestWithoutBothOptInsFailsBeforeAnyProvisioningWrites() {
        TransactionTemplate transactions = mock(TransactionTemplate.class);
        EmployeeRepository employees = mock(EmployeeRepository.class);
        UserAccountRepository accounts = mock(UserAccountRepository.class);
        UserSessionRepository sessions = mock(UserSessionRepository.class);

        assertThrows(IllegalStateException.class, () -> initializer(transactions, employees, accounts, sessions,
                new BCryptPasswordEncoder(4), "Configured!" + java.util.UUID.randomUUID(), "false")
                .run(new DefaultApplicationArguments("--ems.dev-reset-test-passwords=true")));

        verifyNoInteractions(transactions, employees, accounts, sessions);
    }

    private DevelopmentAccountInitializer initializer(TransactionTemplate transactions, EmployeeRepository employees,
            UserAccountRepository accounts, UserSessionRepository sessions, PasswordEncoder encoder,
            String developmentPassword, String resetOptIn) {
        return new DevelopmentAccountInitializer(transactions, accounts, employees, sessions, encoder,
                developmentPassword, resetOptIn);
    }

    private void runTransactionsImmediately(TransactionTemplate transactions) {
        doAnswer(invocation -> {
            java.util.function.Consumer<TransactionStatus> callback = invocation.getArgument(0);
            callback.accept(mock(TransactionStatus.class));
            return null;
        }).when(transactions).executeWithoutResult(any());
    }

    private Employee employee(Long id, String name, String email) {
        Employee employee = new Employee();
        employee.setId(id);
        employee.setName(name);
        employee.setDepartment("Development");
        employee.setEmail(email);
        return employee;
    }
}
