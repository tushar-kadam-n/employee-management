package com.tushar.employee_management.dashboard;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.tushar.employee_management.dto.DashboardResponse;
import com.tushar.employee_management.dto.DepartmentDistribution;
import com.tushar.employee_management.dto.EmployeeResponseDTO;
import com.tushar.employee_management.dto.JoiningStatistic;
import com.tushar.employee_management.employee.DepartmentRepository;
import com.tushar.employee_management.employee.EmployeeRepository;
import com.tushar.employee_management.employee.EmployeeService;
import com.tushar.employee_management.employee.EmploymentStatus;

@Service
public class DashboardService {
    private final EmployeeRepository employees;
    private final DepartmentRepository departments;
    private final EmployeeService employeeService;
    public DashboardService(EmployeeRepository employees, DepartmentRepository departments, EmployeeService employeeService) { this.employees=employees; this.departments=departments; this.employeeService=employeeService; }

    @Transactional(readOnly=true)
    public DashboardResponse summary(int months) {
        long total=employees.count(), active=employees.countByEmploymentStatus(EmploymentStatus.ACTIVE);
        List<DepartmentDistribution> distribution=departments.findAll().stream().map(d -> new DepartmentDistribution(d.getName(),employees.countByDepartmentRecord_Id(d.getId())+employees.countByDepartmentRecordIsNullAndDepartmentIgnoreCase(d.getName()))).toList();
        List<EmployeeResponseDTO> recent=employees.findTop5ByOrderByDateOfJoiningDesc().stream().map(employeeService::toResponse).toList();
        int range=Math.max(1,Math.min(months,12));
        YearMonth current=YearMonth.now();
        List<JoiningStatistic> joins=new ArrayList<>();
        for(int offset=range-1;offset>=0;offset--){ YearMonth month=current.minusMonths(offset); LocalDate start=month.atDay(1), end=month.atEndOfMonth(); joins.add(new JoiningStatistic(month.toString(),employees.countByDateOfJoiningBetween(start,end))); }
        return new DashboardResponse(total,active,total-active,departments.count(),distribution,recent,joins);
    }
}
