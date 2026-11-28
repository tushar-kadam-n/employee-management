package com.tushar.employee_management.auth;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import com.tushar.employee_management.employee.Employee;
import com.tushar.employee_management.employee.EmployeeRepository;

/** One-shot local password reset; requires both environment and command-line opt-ins. */
@Component
@Profile("dev")
@Order(40)
public class DevelopmentEmployeePasswordReset implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DevelopmentEmployeePasswordReset.class);
    private static final int EXPECTED_EMPLOYEE_COUNT = 30;

    private final TransactionTemplate transactions;
    private final EmployeeRepository employees;
    private final UserAccountRepository accounts;
    private final UserSessionRepository sessions;
    private final PasswordEncoder passwordEncoder;
    private final String resetOptIn;
    private final String developmentPassword;

    public DevelopmentEmployeePasswordReset(TransactionTemplate transactions, EmployeeRepository employees,
            UserAccountRepository accounts, UserSessionRepository sessions, PasswordEncoder passwordEncoder,
            @Value("${EMS_DEV_RESET_TEST_PASSWORDS:false}") String resetOptIn,
            @Value("${EMS_DEV_DEMO_PASSWORD:}") String developmentPassword) {
        this.transactions = transactions;
        this.employees = employees;
        this.accounts = accounts;
        this.sessions = sessions;
        this.passwordEncoder = passwordEncoder;
        this.resetOptIn = resetOptIn;
        this.developmentPassword = developmentPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!args.containsOption("ems.dev-reset-test-passwords")) return;
        List<String> values = args.getOptionValues("ems.dev-reset-test-passwords");
        if (!Boolean.parseBoolean(resetOptIn) || values == null || values.size() != 1
                || !Boolean.parseBoolean(values.get(0))) {
            throw new IllegalStateException("Employee password reset requires EMS_DEV_RESET_TEST_PASSWORDS=true and --ems.dev-reset-test-passwords=true.");
        }
        if (developmentPassword.isBlank() || developmentPassword.length() < 12 || developmentPassword.length() > 72) {
            throw new IllegalStateException("EMS_DEV_DEMO_PASSWORD must be configured with 12 to 72 characters for the one-shot development reset.");
        }

        int updated = transactions.execute(status -> resetExistingEmployeeAccounts());
        log.info("One-shot development employee password reset complete: {} existing employee accounts updated; existing refresh sessions revoked.", updated);
    }

    private int resetExistingEmployeeAccounts() {
        List<Employee> staff = employees.findAll().stream()
                .sorted((left, right) -> left.getId().compareTo(right.getId())).toList();
        List<String> invalid = new ArrayList<>();
        Set<String> employeeEmails = new HashSet<>();
        Set<Long> accountIds = new HashSet<>();

        if (staff.size() != EXPECTED_EMPLOYEE_COUNT) {
            invalid.add("expected " + EXPECTED_EMPLOYEE_COUNT + " employee records but found " + staff.size());
        }
        for (Employee employee : staff) {
            String label = "employee " + employee.getId() + " (" + employee.getName() + ")";
            String email = employee.getEmail() == null ? "" : employee.getEmail().trim().toLowerCase(Locale.ROOT);
            UserAccount account = employee.getUserAccount();
            if (email.isBlank()) invalid.add(label + " has no registered email");
            else if (!employeeEmails.add(email)) invalid.add(label + " has a duplicate registered email");
            if (account == null) {
                invalid.add(label + " has no linked account");
                continue;
            }
            if (!accountIds.add(account.getId())) invalid.add(label + " shares a linked account");
            UserAccount emailAccount = email.isBlank() ? null : accounts.findByEmailIgnoreCase(email).orElse(null);
            if (emailAccount == null || !emailAccount.getId().equals(account.getId())
                    || !account.getEmail().trim().equalsIgnoreCase(email)) {
                invalid.add(label + " has an account/email mismatch");
            }
            Employee linkedEmployee = employees.findByUserAccount_Id(account.getId()).orElse(null);
            if (linkedEmployee == null || !linkedEmployee.getId().equals(employee.getId())) {
                invalid.add(label + " is not the sole employee linked to its account");
            }
            if (account.getRole() != UserRole.EMPLOYEE && account.getRole() != UserRole.MANAGER) {
                invalid.add(label + " has a non-employee role");
            }
            if (!account.isEnabled() || !account.isEmailVerified() || account.isSetupRequired()) {
                invalid.add(label + " is not currently eligible to authenticate without another account workflow");
            }
        }

        if (!invalid.isEmpty()) {
            log.error("Development employee password reset was not applied. {} invalid employee/account records: {}",
                    invalid.size(), String.join("; ", invalid));
            throw new IllegalStateException("Cannot reset employee passwords; " + invalid.size()
                    + " employee/account validation issue(s) were found. See the development log for employee IDs.");
        }

        Instant revokedAt = Instant.now();
        for (Employee employee : staff) {
            UserAccount account = employee.getUserAccount();
            account.setPasswordHash(passwordEncoder.encode(developmentPassword));
            account.clearFailedLogins();
            account.invalidateTokens();
            sessions.findByAccount_IdAndRevokedAtIsNull(account.getId()).forEach(session -> session.revoke(revokedAt));
        }
        accounts.saveAll(staff.stream().map(Employee::getUserAccount).toList());
        accounts.flush();

        for (Employee employee : staff) {
            UserAccount account = employee.getUserAccount();
            if (!passwordEncoder.matches(developmentPassword, account.getPasswordHash())) {
                throw new IllegalStateException("Development password verification failed for employee " + employee.getId() + ".");
            }
            if (!account.isEnabled() || account.isLocked() || !account.isEmailVerified() || account.isSetupRequired()) {
                throw new IllegalStateException("Employee " + employee.getId() + " is not eligible to authenticate after password reset.");
            }
        }
        return staff.size();
    }
}
