package com.tushar.employee_management;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import com.tushar.employee_management.employee.Department;
import com.tushar.employee_management.employee.DepartmentRepository;
import com.tushar.employee_management.employee.Employee;
import com.tushar.employee_management.employee.EmployeeRepository;
import com.tushar.employee_management.employee.EmploymentStatus;
import com.tushar.employee_management.employee.EmploymentType;
import com.tushar.employee_management.leave.LeaveType;
import com.tushar.employee_management.leave.LeaveTypeRepository;

@Component
@Profile("!demo-reset")
@Order(10)
public class LegacyDataInitializer implements ApplicationRunner {
    private final TransactionTemplate transactions;
    private final EmployeeRepository employees;
    private final DepartmentRepository departments;
    private final LeaveTypeRepository leaveTypes;

    public LegacyDataInitializer(TransactionTemplate transactions, EmployeeRepository employees, DepartmentRepository departments, LeaveTypeRepository leaveTypes) {
        this.transactions=transactions; this.employees=employees; this.departments=departments; this.leaveTypes=leaveTypes;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (args.containsOption("ems.dev-reset-test-passwords")) return;
        transactions.executeWithoutResult(status -> {
            for (Employee employee : employees.findAll()) {
                if (employee.getFirstName()==null && employee.getName()!=null) {
                    String[] name=employee.getName().trim().split("\\s+",2);
                    employee.setFirstName(name[0]); employee.setLastName(name.length>1?name[1]:"");
                }
                if (employee.getEmploymentStatus()==null) employee.setEmploymentStatus(EmploymentStatus.ACTIVE);
                if (employee.getEmploymentType()==null) employee.setEmploymentType(EmploymentType.FULL_TIME);
                if (employee.getDepartmentRecord()==null && employee.getDepartment()!=null && !employee.getDepartment().isBlank()) {
                    Department department=departments.findByNameIgnoreCase(employee.getDepartment().trim()).orElseGet(() -> {
                        Department created=new Department(); created.setName(employee.getDepartment().trim()); return departments.save(created);
                    });
                    employee.setDepartmentRecord(department);
                }
            }
            employees.flush();
            seedLeaveType("Casual Leave",12,"Casual");
            seedLeaveType("Sick Leave",10,"Sick");
            seedLeaveType("Earned Leave",15,"Earned");
        });
    }

    private void seedLeaveType(String name, double days, String alias) {
        if (leaveTypes.findByNameIgnoreCase(name).isPresent()) return;
        LeaveType existingAlias = leaveTypes.findByNameIgnoreCase(alias).orElse(null);
        if (existingAlias != null) {
            existingAlias.setName(name);
            leaveTypes.save(existingAlias);
            return;
        }
        LeaveType type=new LeaveType(); type.setName(name); type.setAnnualAllowance(days); leaveTypes.save(type);
    }
}
