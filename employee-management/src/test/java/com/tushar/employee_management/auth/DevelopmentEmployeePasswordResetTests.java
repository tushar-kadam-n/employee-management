package com.tushar.employee_management.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import com.tushar.employee_management.employee.Employee;
import com.tushar.employee_management.employee.EmployeeRepository;

class DevelopmentEmployeePasswordResetTests {
    @Test
    @SuppressWarnings("unchecked")
    void oneShotResetHashesAllThirtyAccountsAndPreservesEmployeeRoles() {
        String developmentPassword = "Local!" + UUID.randomUUID() + "2026";
        TransactionTemplate transactions = mock(TransactionTemplate.class);
        EmployeeRepository employees = mock(EmployeeRepository.class);
        UserAccountRepository accounts = mock(UserAccountRepository.class);
        UserSessionRepository sessions = mock(UserSessionRepository.class);
        PasswordEncoder encoder = new BCryptPasswordEncoder(4);
        List<Employee> staff = new ArrayList<>();
        List<UserAccount> linkedAccounts = new ArrayList<>();
        List<UserSession> activeSessions = new ArrayList<>();

        for (int index = 1; index <= 30; index++) {
            long id = index;
            String email = "employee" + index + "@northstar.example.test";
            UserRole role = index % 7 == 0 ? UserRole.MANAGER : UserRole.EMPLOYEE;
            Employee employee = mock(Employee.class);
            UserAccount account = mock(UserAccount.class);
            AtomicReference<String> savedHash = new AtomicReference<>();
            when(employee.getId()).thenReturn(id);
            when(employee.getName()).thenReturn("Employee " + index);
            when(employee.getEmail()).thenReturn(email);
            when(employee.getUserAccount()).thenReturn(account);
            when(account.getId()).thenReturn(id + 100);
            when(account.getEmail()).thenReturn(email);
            when(account.getRole()).thenReturn(role);
            when(account.isEnabled()).thenReturn(true);
            when(account.isEmailVerified()).thenReturn(true);
            when(account.isSetupRequired()).thenReturn(false);
            when(account.isLocked()).thenReturn(false);
            when(account.getPasswordHash()).thenAnswer(invocation -> savedHash.get());
            org.mockito.Mockito.doAnswer(invocation -> {
                savedHash.set(invocation.getArgument(0));
                return null;
            }).when(account).setPasswordHash(any());
            when(accounts.findByEmailIgnoreCase(email)).thenReturn(Optional.of(account));
            when(employees.findByUserAccount_Id(id + 100)).thenReturn(Optional.of(employee));
            UserSession activeSession = mock(UserSession.class);
            when(sessions.findByAccount_IdAndRevokedAtIsNull(id + 100)).thenReturn(List.of(activeSession));
            activeSessions.add(activeSession);
            staff.add(employee);
            linkedAccounts.add(account);
        }
        when(employees.findAll()).thenReturn(staff);
        when(transactions.execute(any(TransactionCallback.class))).thenAnswer(invocation ->
                ((TransactionCallback<Integer>) invocation.getArgument(0)).doInTransaction(mock(TransactionStatus.class)));

        DevelopmentEmployeePasswordReset reset = new DevelopmentEmployeePasswordReset(transactions, employees,
                accounts, sessions, encoder, "true", developmentPassword);
        reset.run(new DefaultApplicationArguments("--ems.dev-reset-test-passwords=true"));

        ArgumentCaptor<String> hashes = ArgumentCaptor.forClass(String.class);
        linkedAccounts.forEach(account -> verify(account).setPasswordHash(hashes.capture()));
        assertEquals(30, hashes.getAllValues().size());
        assertTrue(hashes.getAllValues().stream().allMatch(hash -> encoder.matches(developmentPassword, hash)));
        linkedAccounts.forEach(account -> verify(account).invalidateTokens());
        linkedAccounts.forEach(account -> verify(account).clearFailedLogins());
        linkedAccounts.forEach(account -> verify(account, never()).setRole(any()));
        linkedAccounts.forEach(account -> verify(sessions).findByAccount_IdAndRevokedAtIsNull(account.getId()));
        activeSessions.forEach(session -> verify(session).revoke(any()));
        verify(accounts).saveAll(linkedAccounts);
    }

    @Test
    void resetDoesNotRunWithoutTheExplicitCommandLineFlag() {
        TransactionTemplate transactions = mock(TransactionTemplate.class);
        EmployeeRepository employees = mock(EmployeeRepository.class);
        UserAccountRepository accounts = mock(UserAccountRepository.class);
        UserSessionRepository sessions = mock(UserSessionRepository.class);
        DevelopmentEmployeePasswordReset reset = new DevelopmentEmployeePasswordReset(transactions, employees,
                accounts, sessions, new BCryptPasswordEncoder(4), "true", generatedPassword());

        reset.run(new DefaultApplicationArguments("--spring.profiles.active=dev"));

        verifyNoInteractions(transactions, employees, accounts, sessions);
    }

    @Test
    void commandLineFlagDoesNotBypassMissingEnvironmentOptIn() {
        TransactionTemplate transactions = mock(TransactionTemplate.class);
        EmployeeRepository employees = mock(EmployeeRepository.class);
        UserAccountRepository accounts = mock(UserAccountRepository.class);
        UserSessionRepository sessions = mock(UserSessionRepository.class);
        DevelopmentEmployeePasswordReset reset = new DevelopmentEmployeePasswordReset(transactions, employees,
                accounts, sessions, new BCryptPasswordEncoder(4), "false", generatedPassword());

        assertThrows(IllegalStateException.class,
                () -> reset.run(new DefaultApplicationArguments("--ems.dev-reset-test-passwords=true")));
        verifyNoInteractions(transactions, employees, accounts, sessions);
    }

    private String generatedPassword() { return "Local!" + UUID.randomUUID() + "2026"; }
}
