package com.tushar.employee_management.auth;

import java.util.Locale;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.tushar.employee_management.employee.Employee;
import com.tushar.employee_management.employee.EmployeeRepository;
import com.tushar.employee_management.employee.EmploymentStatus;

/** Adds local demo accounts without modifying or clearing EMS records. */
@Component
@Profile("dev")
public class DevelopmentAccountInitializer implements ApplicationRunner {
    public static final String DEVELOPMENT_PASSWORD = "EmsDemo!2026";

    private final TransactionTemplate transactions;
    private final UserAccountRepository accounts;
    private final EmployeeRepository employees;
    private final PasswordEncoder passwordEncoder;

    public DevelopmentAccountInitializer(TransactionTemplate transactions, UserAccountRepository accounts,
            EmployeeRepository employees, PasswordEncoder passwordEncoder) {
        this.transactions = transactions;
        this.accounts = accounts;
        this.employees = employees;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        transactions.executeWithoutResult(status -> {
            Employee manager = employees.findAll().stream()
                    .filter(employee -> employee.getEmploymentStatus() == EmploymentStatus.ACTIVE)
                    .filter(employee -> employee.getDesignation() != null && employee.getDesignation().toLowerCase(Locale.ROOT).contains("manager"))
                    .findFirst().orElse(null);
            Employee employee = manager == null ? employees.findAll().stream()
                    .filter(person -> person.getEmploymentStatus() == EmploymentStatus.ACTIVE).findFirst().orElse(null)
                    : employees.findByReportingManager_Id(manager.getId()).stream()
                            .filter(person -> person.getEmploymentStatus() == EmploymentStatus.ACTIVE).findFirst().orElse(manager);

            createIfMissing("admin@dev.example.test", "Development Admin", UserRole.ADMIN, null);
            createIfMissing("hr@dev.example.test", "Development HR", UserRole.HR, null);
            createIfMissing("manager@dev.example.test", manager == null ? "Development Manager" : manager.getName(), UserRole.MANAGER, manager);
            createIfMissing("employee@dev.example.test", employee == null ? "Development Employee" : employee.getName(), UserRole.EMPLOYEE, employee);
        });
    }

    private void createIfMissing(String email, String displayName, UserRole role, Employee employee) {
        if (accounts.findByEmailIgnoreCase(email).isPresent()) return;
        UserAccount account = new UserAccount();
        account.setEmail(email);
        account.setDisplayName(displayName);
        account.setPasswordHash(passwordEncoder.encode(DEVELOPMENT_PASSWORD));
        account.setRole(role);
        account.setEnabled(true);
        account.setEmailVerified(true);
        account = accounts.save(account);
        if (employee != null && employee.getUserAccount() == null) {
            employee.setUserAccount(account);
            employees.save(employee);
        }
    }
}
