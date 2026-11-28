package com.tushar.employee_management.auth;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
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

/** Provisions and activates individual employee accounts for local development. */
@Component
@Profile("dev")
@Order(30)
public class DevelopmentAccountInitializer implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DevelopmentAccountInitializer.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final TransactionTemplate transactions;
    private final UserAccountRepository accounts;
    private final EmployeeRepository employees;
    private final UserSessionRepository sessions;
    private final PasswordEncoder passwordEncoder;
    private final String developmentAdminPassword;
    private final String resetOptIn;

    public DevelopmentAccountInitializer(TransactionTemplate transactions, UserAccountRepository accounts,
            EmployeeRepository employees, UserSessionRepository sessions, PasswordEncoder passwordEncoder,
            @Value("${EMS_DEV_DEMO_PASSWORD:}") String developmentAdminPassword,
            @Value("${EMS_DEV_RESET_TEST_PASSWORDS:false}") String resetOptIn) {
        this.transactions = transactions;
        this.accounts = accounts;
        this.employees = employees;
        this.sessions = sessions;
        this.passwordEncoder = passwordEncoder;
        this.developmentAdminPassword = developmentAdminPassword;
        this.resetOptIn = resetOptIn;
    }

    @Override
    public void run(ApplicationArguments args) {
        boolean resetRequested = validateResetInvocation(args);
        validateDevelopmentAdminPassword();
        transactions.executeWithoutResult(status -> {
            List<Employee> staff = employees.findAll().stream()
                    .sorted((left, right) -> left.getId().compareTo(right.getId())).toList();
            Set<String> employeeEmails = new HashSet<>();
            int created = 0;
            int linked = 0;
            int renamed = 0;
            int activated = 0;
            for (Employee employee : staff) {
                String email = normalizeEmployeeEmail(employee);
                if (!employeeEmails.add(email)) {
                    throw new IllegalStateException("Development employees must have unique registered email addresses: " + email);
                }
                UserAccount account = employee.getUserAccount();
                if (account == null) {
                    account = accounts.findByEmailIgnoreCase(email).orElse(null);
                    if (account != null) {
                        Employee alreadyLinked = employees.findByUserAccount_Id(account.getId()).orElse(null);
                        if (alreadyLinked != null && !alreadyLinked.getId().equals(employee.getId())) {
                            throw new IllegalStateException("The employee email " + email + " is linked to a different employee.");
                        }
                        employee.setUserAccount(account);
                        employees.save(employee);
                        linked++;
                    } else {
                        account = newEmployeeAccount(employee, email);
                        account = accounts.save(account);
                        employee.setUserAccount(account);
                        employees.save(employee);
                        created++;
                    }
                }

                boolean accountChanged = false;
                if (!account.getEmail().trim().equalsIgnoreCase(email)) {
                    UserAccount emailOwner = accounts.findByEmailIgnoreCase(email).orElse(null);
                    if (emailOwner != null && !emailOwner.getId().equals(account.getId())) {
                        throw new IllegalStateException("Cannot update the linked account for " + email
                                + ": another account already uses the employee's registered email.");
                    }
                    account.setEmail(email);
                    account.setDisplayName(employee.getName());
                    accountChanged = true;
                    renamed++;
                }

                boolean needsActivation = !account.isEnabled() || !account.isEmailVerified() || account.isSetupRequired();
                if (needsActivation) {
                    account.setEnabled(true);
                    account.setEmailVerified(true);
                    account.setSetupRequired(false);
                    accountChanged = true;
                    activated++;
                }
                if (accountChanged) {
                    account.invalidateTokens();
                    sessions.findByAccount_IdAndRevokedAtIsNull(account.getId())
                            .forEach(session -> session.revoke(Instant.now()));
                    accounts.save(account);
                }
            }

            if (!resetRequested) ensureOptionalAdminAndHrAccounts();
            log.info("Development employee accounts ready: {} created, {} existing accounts linked, {} legacy login emails updated, {} accounts activated.",
                    created, linked, renamed, activated);
        });
    }

    private UserAccount newEmployeeAccount(Employee employee, String email) {
        UserAccount account = new UserAccount();
        account.setEmail(email);
        account.setDisplayName(employee.getName());
        // The random bootstrap secret is only a BCrypt hash; the explicit dev reset assigns the shared test password.
        account.setPasswordHash(passwordEncoder.encode(randomBootstrapSecret()));
        account.setRole(isManager(employee) ? UserRole.MANAGER : UserRole.EMPLOYEE);
        account.setEnabled(true);
        account.setEmailVerified(true);
        account.setSetupRequired(false);
        return account;
    }

    private boolean isManager(Employee employee) {
        String designation = employee.getDesignation();
        return (designation != null && designation.toLowerCase(Locale.ROOT).contains("manager"))
                || !employees.findByReportingManager_Id(employee.getId()).isEmpty();
    }

    private String normalizeEmployeeEmail(Employee employee) {
        String email = employee.getEmail();
        if (email == null || email.isBlank()) {
            throw new IllegalStateException("Cannot provision an employee account without a registered email (employee "
                    + employee.getId() + ").");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String randomBootstrapSecret() {
        byte[] bytes = new byte[48];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private void validateDevelopmentAdminPassword() {
        if (!developmentAdminPassword.isBlank()
                && (developmentAdminPassword.length() < 12 || developmentAdminPassword.length() > 72)) {
            throw new IllegalStateException("EMS_DEV_DEMO_PASSWORD must contain 12 to 72 characters.");
        }
    }

    private boolean validateResetInvocation(ApplicationArguments args) {
        if (!args.containsOption("ems.dev-reset-test-passwords")) return false;
        List<String> values = args.getOptionValues("ems.dev-reset-test-passwords");
        if (!Boolean.parseBoolean(resetOptIn) || values == null || values.size() != 1
                || !Boolean.parseBoolean(values.get(0))) {
            throw new IllegalStateException("Employee password reset requires EMS_DEV_RESET_TEST_PASSWORDS=true and --ems.dev-reset-test-passwords=true.");
        }
        if (developmentAdminPassword.isBlank() || developmentAdminPassword.length() < 12
                || developmentAdminPassword.length() > 72) {
            throw new IllegalStateException("EMS_DEV_DEMO_PASSWORD must be configured with 12 to 72 characters for the one-shot development reset.");
        }
        return true;
    }

    private void ensureOptionalAdminAndHrAccounts() {
        if (developmentAdminPassword.isBlank()) {
            log.info("Preserving existing Admin/HR accounts. Set EMS_DEV_DEMO_PASSWORD only to add missing local Admin/HR accounts.");
            return;
        }
        createAdminOrHrIfMissing("admin@dev.example.test", "Development Admin", UserRole.ADMIN);
        createAdminOrHrIfMissing("hr@dev.example.test", "Development HR", UserRole.HR);
    }

    private void createAdminOrHrIfMissing(String email, String displayName, UserRole role) {
        if (accounts.findByEmailIgnoreCase(email).isPresent()) return;
        UserAccount account = new UserAccount();
        account.setEmail(email);
        account.setDisplayName(displayName);
        account.setPasswordHash(passwordEncoder.encode(developmentAdminPassword));
        account.setRole(role);
        account.setEnabled(true);
        account.setEmailVerified(true);
        account.setSetupRequired(false);
        accounts.save(account);
    }
}
