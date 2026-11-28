package com.tushar.employee_management;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.tushar.employee_management.attendance.Attendance;
import com.tushar.employee_management.attendance.AttendanceRepository;
import com.tushar.employee_management.attendance.AttendanceStatus;
import com.tushar.employee_management.employee.Department;
import com.tushar.employee_management.employee.DepartmentRepository;
import com.tushar.employee_management.employee.Designation;
import com.tushar.employee_management.employee.DesignationRepository;
import com.tushar.employee_management.employee.Employee;
import com.tushar.employee_management.employee.EmployeeRepository;
import com.tushar.employee_management.employee.EmploymentStatus;
import com.tushar.employee_management.employee.EmploymentType;
import com.tushar.employee_management.leave.LeaveBalance;
import com.tushar.employee_management.leave.LeaveBalanceRepository;
import com.tushar.employee_management.leave.LeaveRequest;
import com.tushar.employee_management.leave.LeaveRequestRepository;
import com.tushar.employee_management.leave.LeaveStatus;
import com.tushar.employee_management.leave.LeaveType;
import com.tushar.employee_management.leave.LeaveTypeRepository;

/** Recreates deterministic demo data only when the explicit {@code demo-reset} profile is active. */
@Component
@Profile("demo-reset")
public class DevelopmentDataInitializer implements ApplicationRunner {
    private final TransactionTemplate transactions;
    private final EmployeeRepository employees;
    private final DepartmentRepository departments;
    private final DesignationRepository designations;
    private final AttendanceRepository attendance;
    private final LeaveRequestRepository leaveRequests;
    private final LeaveBalanceRepository leaveBalances;
    private final LeaveTypeRepository leaveTypes;

    public DevelopmentDataInitializer(TransactionTemplate transactions, EmployeeRepository employees,
            DepartmentRepository departments, DesignationRepository designations,
            AttendanceRepository attendance, LeaveRequestRepository leaveRequests,
            LeaveBalanceRepository leaveBalances, LeaveTypeRepository leaveTypes) {
        this.transactions = transactions;
        this.employees = employees;
        this.departments = departments;
        this.designations = designations;
        this.attendance = attendance;
        this.leaveRequests = leaveRequests;
        this.leaveBalances = leaveBalances;
        this.leaveTypes = leaveTypes;
    }

    @Override
    public void run(ApplicationArguments args) {
        transactions.executeWithoutResult(status -> {
            clearExistingData();
            seedDepartmentsAndDesignations();
            List<Employee> people = seedEmployees();
            seedAttendance(people);
            seedLeave(people);
        });
    }

    private void clearExistingData() {
        attendance.deleteAllInBatch();
        leaveRequests.deleteAllInBatch();
        leaveBalances.deleteAllInBatch();

        List<Employee> people = employees.findAll();
        people.forEach(person -> {
            person.setReportingManager(null);
            person.setDepartmentRecord(null);
            person.setDesignationRecord(null);
        });
        employees.saveAll(people);
        employees.flush();

        List<Department> existingDepartments = departments.findAll();
        existingDepartments.forEach(department -> department.setManager(null));
        departments.saveAll(existingDepartments);
        departments.flush();

        designations.deleteAllInBatch();
        departments.deleteAllInBatch();
        employees.deleteAllInBatch();
        leaveTypes.deleteAllInBatch();
    }

    private Map<String, Department> seedDepartmentsAndDesignations() {
        Map<String, Department> result = new HashMap<>();
        Map<String, List<String>> roles = new HashMap<>();
        roles.put("Engineering", List.of("Software Engineer", "Senior Software Engineer", "Team Lead", "Engineering Manager"));
        roles.put("Human Resources", List.of("HR Executive", "HR Manager"));
        roles.put("Finance", List.of("Financial Analyst", "Finance Manager"));
        roles.put("Sales", List.of("Sales Executive", "Sales Manager"));
        roles.put("Marketing", List.of("Marketing Executive", "Marketing Manager"));
        roles.put("Operations", List.of("Operations Executive", "Operations Manager"));

        for (String name : List.of("Engineering", "Human Resources", "Finance", "Sales", "Marketing", "Operations")) {
            Department department = new Department();
            department.setName(name);
            department.setDescription(descriptionFor(name));
            department = departments.save(department);
            result.put(name, department);
            for (String role : roles.get(name)) {
                Designation designation = new Designation();
                designation.setName(role);
                designation.setDepartment(department);
                designation.setDescription(role + " in " + name);
                designations.save(designation);
            }
        }
        return result;
    }

    private List<Employee> seedEmployees() {
        Map<String, Department> departmentByName = new HashMap<>();
        departments.findAll().forEach(d -> departmentByName.put(d.getName(), d));
        Map<String, Designation> designationByName = new HashMap<>();
        designations.findAll().forEach(d -> designationByName.put(d.getName(), d));

        String[][] rows = {
            {"Aarav", "Mehta", "Engineering", "Engineering Manager", "FULL_TIME", "ACTIVE", "0"},
            {"Ishita", "Rao", "Engineering", "Team Lead", "FULL_TIME", "ACTIVE", "0"},
            {"Kabir", "Nair", "Engineering", "Senior Software Engineer", "FULL_TIME", "ACTIVE", "1"},
            {"Ananya", "Kulkarni", "Engineering", "Software Engineer", "FULL_TIME", "ACTIVE", "1"},
            {"Vihaan", "Desai", "Engineering", "Software Engineer", "CONTRACT", "ACTIVE", "1"},
            {"Mira", "Bose", "Engineering", "Senior Software Engineer", "PART_TIME", "ACTIVE", "1"},
            {"Reyansh", "Iyer", "Human Resources", "HR Manager", "FULL_TIME", "ACTIVE", "6"},
            {"Tara", "Menon", "Human Resources", "HR Executive", "FULL_TIME", "ACTIVE", "6"},
            {"Neil", "Chatterjee", "Human Resources", "HR Executive", "PART_TIME", "ACTIVE", "6"},
            {"Aditi", "Shetty", "Human Resources", "HR Executive", "FULL_TIME", "ACTIVE", "6"},
            {"Arjun", "Pillai", "Finance", "Finance Manager", "FULL_TIME", "ACTIVE", "10"},
            {"Diya", "Saxena", "Finance", "Financial Analyst", "FULL_TIME", "ACTIVE", "10"},
            {"Rohan", "Gokhale", "Finance", "Financial Analyst", "CONTRACT", "ACTIVE", "10"},
            {"Sana", "Kapoor", "Finance", "Financial Analyst", "FULL_TIME", "ACTIVE", "10"},
            {"Kiaan", "Patil", "Sales", "Sales Manager", "FULL_TIME", "ACTIVE", "14"},
            {"Myra", "Bhat", "Sales", "Sales Executive", "FULL_TIME", "ACTIVE", "14"},
            {"Dev", "Rangan", "Sales", "Sales Executive", "CONTRACT", "ACTIVE", "14"},
            {"Riya", "Thomas", "Sales", "Sales Executive", "FULL_TIME", "INACTIVE", "14"},
            {"Advik", "Pawar", "Marketing", "Marketing Manager", "FULL_TIME", "ACTIVE", "18"},
            {"Zoya", "Fernandes", "Marketing", "Marketing Executive", "FULL_TIME", "ACTIVE", "18"},
            {"Parth", "Shah", "Marketing", "Marketing Executive", "PART_TIME", "ACTIVE", "18"},
            {"Nisha", "Dutta", "Marketing", "Marketing Executive", "FULL_TIME", "ACTIVE", "18"},
            {"Atharv", "Joshi", "Operations", "Operations Manager", "FULL_TIME", "ACTIVE", "22"},
            {"Ira", "Mishra", "Operations", "Operations Executive", "FULL_TIME", "ACTIVE", "22"},
            {"Yash", "Kamat", "Operations", "Operations Executive", "CONTRACT", "ACTIVE", "22"},
            {"Saanvi", "Lal", "Operations", "Operations Executive", "FULL_TIME", "ACTIVE", "22"},
            {"Manav", "Krishnan", "Engineering", "Software Engineer", "FULL_TIME", "ACTIVE", "1"},
            {"Avni", "Bajaj", "Engineering", "Senior Software Engineer", "FULL_TIME", "INACTIVE", "1"},
            {"Dhruv", "Sengupta", "Finance", "Financial Analyst", "FULL_TIME", "ACTIVE", "10"},
            {"Kavya", "Naidu", "Sales", "Sales Executive", "FULL_TIME", "ACTIVE", "14"}
        };

        List<Employee> result = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int i = 0; i < rows.length; i++) {
            String[] row = rows[i];
            Employee person = new Employee();
            person.setFirstName(row[0]);
            person.setLastName(row[1]);
            person.setName(row[0] + " " + row[1]);
            person.setDepartment(row[2]);
            person.setDepartmentRecord(departmentByName.get(row[2]));
            person.setDesignation(row[3]);
            person.setDesignationRecord(designationByName.get(row[3]));
            person.setEmploymentType(EmploymentType.valueOf(row[4]));
            person.setEmploymentStatus(EmploymentStatus.valueOf(row[5]));
            person.setEmail((row[0] + "." + row[1] + String.format("%02d", i + 1)).toLowerCase() + "@dev.example.test");
            person.setPhoneNumber("+91 90000 " + String.format("%5d", 10000 + i).replace(' ', '0'));
            person.setDateOfBirth(LocalDate.of(1987 + (i % 12), 1 + (i * 5 % 12), 1 + (i * 7 % 27)));
            person.setGender(i % 3 == 0 ? "Female" : (i % 3 == 1 ? "Male" : "Non-binary"));
            person.setDateOfJoining(today.minusMonths(2 + ((i * 7) % 65)).withDayOfMonth(1 + (i * 3 % 27)));
            person.setAddress((100 + i) + " Sample Residency, " + cityFor(i) + ", India");
            result.add(employees.save(person));
        }
        employees.flush();

        for (int i = 0; i < rows.length; i++) {
            int managerIndex = Integer.parseInt(rows[i][6]);
            if (managerIndex != i) result.get(i).setReportingManager(result.get(managerIndex));
        }
        employees.saveAll(result);

        Map<String, Employee> departmentManagers = Map.of(
                "Engineering", result.get(0), "Human Resources", result.get(6), "Finance", result.get(10),
                "Sales", result.get(14), "Marketing", result.get(18), "Operations", result.get(22));
        departments.findAll().forEach(department -> department.setManager(departmentManagers.get(department.getName())));
        departments.saveAll(departments.findAll());
        return result;
    }

    private void seedAttendance(List<Employee> people) {
        LocalDate today = LocalDate.now();
        List<Attendance> records = new ArrayList<>();
        for (int offset = 0; offset < 30; offset++) {
            LocalDate date = today.minusDays(offset);
            if (date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY) continue;
            for (int employeeIndex = 0; employeeIndex < people.size(); employeeIndex++) {
                Employee person = people.get(employeeIndex);
                if (person.getEmploymentStatus() != EmploymentStatus.ACTIVE) continue;
                if (person.getDateOfJoining().isAfter(date)) continue;
                Attendance record = new Attendance();
                record.setEmployee(person);
                record.setAttendanceDate(date);
                int pattern = Math.floorMod(employeeIndex * 3 + offset, 19);
                if (pattern == 0) {
                    record.setStatus(AttendanceStatus.ABSENT);
                } else if (pattern == 1) {
                    record.setStatus(AttendanceStatus.HALF_DAY);
                    record.setCheckIn(LocalTime.of(9, 10 + employeeIndex % 30));
                    record.setCheckOut(LocalTime.of(13, 0 + employeeIndex % 30));
                } else {
                    record.setStatus(AttendanceStatus.PRESENT);
                    record.setCheckIn(LocalTime.of(8, 45).plusMinutes(employeeIndex % 30));
                    record.setCheckOut(LocalTime.of(17, 15 + employeeIndex % 30));
                }
                records.add(record);
            }
        }
        attendance.saveAll(records);
    }

    private void seedLeave(List<Employee> people) {
        LeaveType casual = saveLeaveType("Casual Leave", 12);
        LeaveType sick = saveLeaveType("Sick Leave", 10);
        LeaveType earned = saveLeaveType("Earned Leave", 15);
        List<LeaveType> types = List.of(casual, sick, earned);
        int year = LocalDate.now().getYear();
        Map<String, LeaveBalance> balances = new HashMap<>();
        for (Employee person : people) {
            for (LeaveType type : types) {
                LeaveBalance balance = new LeaveBalance();
                balance.setEmployee(person);
                balance.setLeaveType(type);
                balance.setLeaveYear(year);
                balance.setEntitled(type.getAnnualAllowance());
                balance.setUsed(0);
                balances.put(balanceKey(person, type), leaveBalances.save(balance));
            }
        }

        Object[][] requests = {
            {2, casual, -49, 2, LeaveStatus.APPROVED, "Family visit"},
            {3, sick, -42, 1, LeaveStatus.APPROVED, "Recovery after seasonal illness"},
            {7, earned, -36, 3, LeaveStatus.APPROVED, "Planned personal time"},
            {11, casual, -29, 1, LeaveStatus.APPROVED, "Family commitment"},
            {15, sick, -22, 2, LeaveStatus.APPROVED, "Medical rest"},
            {19, earned, -15, 4, LeaveStatus.APPROVED, "Personal travel"},
            {23, casual, -8, 1, LeaveStatus.APPROVED, "House move"},
            {25, earned, -4, 2, LeaveStatus.APPROVED, "Family event"},
            {4, casual, 5, 2, LeaveStatus.PENDING, "Planned family visit"},
            {8, earned, 12, 3, LeaveStatus.PENDING, "Personal travel request"},
            {12, sick, 8, 1, LeaveStatus.PENDING, "Scheduled medical appointment"},
            {16, casual, 19, 2, LeaveStatus.PENDING, "Family function"},
            {20, earned, 25, 4, LeaveStatus.PENDING, "Annual break"},
            {5, casual, -53, 1, LeaveStatus.REJECTED, "Requested day off"},
            {28, earned, -45, 2, LeaveStatus.REJECTED, "Extended personal travel"},
            {13, sick, -31, 1, LeaveStatus.REJECTED, "Medical appointment"},
            {17, casual, -18, 2, LeaveStatus.REJECTED, "Family visit"},
            {21, earned, -10, 3, LeaveStatus.REJECTED, "Personal travel"},
            {9, casual, -3, 2, LeaveStatus.APPROVED, "Recovery after a scheduled procedure"}
        };
        LocalDate today = LocalDate.now();
        for (Object[] row : requests) {
            Employee person = people.get((int) row[0]);
            LeaveType type = (LeaveType) row[1];
            LocalDate start = today.plusDays((int) row[2]);
            LocalDate end = start.plusDays((int) row[3] - 1);
            LeaveStatus state = (LeaveStatus) row[4];
            LeaveRequest request = new LeaveRequest();
            request.setEmployee(person);
            request.setLeaveType(type);
            request.setStartDate(start);
            request.setEndDate(end);
            request.setReason((String) row[5]);
            request.setStatus(state);
            request.setRequestedAt(state == LeaveStatus.PENDING ? today.minusDays(1 + ((int) row[0] % 6)) : start.minusDays(10));
            leaveRequests.save(request);
            if (state == LeaveStatus.APPROVED && start.getYear() == year) {
                LeaveBalance balance = balances.get(balanceKey(person, type));
                balance.setUsed(balance.getUsed() + (int) row[3]);
            }
        }
        leaveBalances.saveAll(balances.values());
    }

    private LeaveType saveLeaveType(String name, double allowance) {
        LeaveType type = new LeaveType();
        type.setName(name);
        type.setAnnualAllowance(allowance);
        return leaveTypes.save(type);
    }

    private String balanceKey(Employee employee, LeaveType type) { return employee.getId() + ":" + type.getId(); }
    private String descriptionFor(String department) { return "Fictional demo team for " + department.toLowerCase() + " operations."; }
    private String cityFor(int index) { return List.of("Pune", "Bengaluru", "Hyderabad", "Mumbai", "Chennai", "Ahmedabad").get(index % 6); }
}
