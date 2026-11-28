package com.tushar.employee_management;

import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import com.tushar.employee_management.employee.DepartmentRepository;
import com.tushar.employee_management.employee.Employee;
import com.tushar.employee_management.employee.EmployeeRepository;
import com.tushar.employee_management.leave.LeaveDataCorrectionService;

/** Idempotent cleanup for known placeholder values in local development data. */
@Component
@Profile("dev")
@Order(20)
public class DevelopmentDataCorrectionInitializer implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DevelopmentDataCorrectionInitializer.class);
    private final TransactionTemplate transactions;
    private final EmployeeRepository employees;
    private final DepartmentRepository departments;
    private final LeaveDataCorrectionService leaveData;

    public DevelopmentDataCorrectionInitializer(TransactionTemplate transactions, EmployeeRepository employees,
            DepartmentRepository departments, LeaveDataCorrectionService leaveData) {
        this.transactions = transactions;
        this.employees = employees;
        this.departments = departments;
        this.leaveData = leaveData;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (args.containsOption("ems.dev-reset-test-passwords")) return;
        transactions.executeWithoutResult(status -> {
            int employeeEmailsUpdated = 0;
            int addressesUpdated = 0;
            for (Employee employee : employees.findAll()) {
                String email = employee.getEmail();
                if (email != null && email.toLowerCase(Locale.ROOT).endsWith("@dev.example.test")) {
                    String localPart = ((employee.getFirstName() == null ? "" : employee.getFirstName()) + "."
                            + (employee.getLastName() == null ? "" : employee.getLastName()))
                            .replaceAll("[^A-Za-z0-9.]+", "").replaceAll("^\\.|\\.$", "").toLowerCase(Locale.ROOT);
                    if (localPart.isBlank() || employees.existsByEmailIgnoreCaseAndIdNot(localPart + "@northstar.example.test", employee.getId())) {
                        localPart += "." + employee.getId();
                    }
                    employee.setEmail(localPart + "@northstar.example.test");
                    employeeEmailsUpdated++;
                }
                String address = employee.getAddress();
                if (address != null && address.matches("\\d+ Sample Residency, .+, India")) {
                    employee.setAddress(address.replace(" Sample Residency, ", " Northstar Residency, "));
                    addressesUpdated++;
                }
            }
            employees.saveAll(employees.findAll());

            int descriptionsUpdated = 0;
            for (var department : departments.findAll()) {
                if (department.getDescription() != null && department.getDescription().startsWith("Fictional demo team for ")) {
                    department.setDescription("Provides the " + department.getName() + " function for Northstar Services.");
                    descriptionsUpdated++;
                }
            }
            departments.flush();
            leaveData.consolidateLegacyTypes();
            log.info("Development data correction complete: {} employee emails, {} addresses, and {} department descriptions updated.",
                    employeeEmailsUpdated, addressesUpdated, descriptionsUpdated);
        });
    }
}
