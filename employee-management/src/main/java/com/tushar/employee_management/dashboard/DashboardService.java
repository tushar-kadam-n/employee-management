package com.tushar.employee_management.dashboard;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import com.tushar.employee_management.dto.DashboardResponse;
import com.tushar.employee_management.dto.DepartmentDistribution;
import com.tushar.employee_management.dto.EmployeeResponseDTO;
import com.tushar.employee_management.dto.JoiningStatistic;
import com.tushar.employee_management.employee.DepartmentRepository;
import com.tushar.employee_management.employee.EmployeeRepository;
import com.tushar.employee_management.employee.EmployeeService;
import com.tushar.employee_management.employee.EmploymentStatus;
import com.tushar.employee_management.auth.EmployeeAccessPolicy;
import com.tushar.employee_management.auth.UserRole;
import com.tushar.employee_management.attendance.AttendanceService;
import com.tushar.employee_management.attendance.AttendanceStatus;
import com.tushar.employee_management.leave.LeaveService;
import com.tushar.employee_management.leave.LeaveRequestRepository;
import com.tushar.employee_management.leave.LeaveStatus;
import com.tushar.employee_management.auth.UserAccountRepository;
import com.tushar.employee_management.dto.PersonalDashboardResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DashboardService {
    private final EmployeeRepository employees;
    private final DepartmentRepository departments;
    private final EmployeeService employeeService;
    private final EmployeeAccessPolicy accessPolicy;
    private final AttendanceService attendance;
    private final LeaveService leaveService;
    private final LeaveRequestRepository leaveRequests;
    private final com.tushar.employee_management.attendance.AttendanceRepository attendanceRepository;
    private final UserAccountRepository accounts;
    public DashboardService(EmployeeRepository employees, DepartmentRepository departments, EmployeeService employeeService,
            EmployeeAccessPolicy accessPolicy, AttendanceService attendance, LeaveService leaveService, LeaveRequestRepository leaveRequests,
            com.tushar.employee_management.attendance.AttendanceRepository attendanceRepository,UserAccountRepository accounts) {
        this.employees=employees; this.departments=departments; this.employeeService=employeeService;this.accessPolicy=accessPolicy;this.attendance=attendance;this.leaveService=leaveService;this.leaveRequests=leaveRequests;this.attendanceRepository=attendanceRepository;this.accounts=accounts;
    }

    @Transactional
    public DashboardResponse summary(int months) {
        long total=employees.count(), active=employees.countByEmploymentStatus(EmploymentStatus.ACTIVE);
        List<DepartmentDistribution> distribution=departments.findAll().stream().map(d -> new DepartmentDistribution(d.getName(),employees.countByDepartmentRecord_Id(d.getId())+employees.countByDepartmentRecordIsNullAndDepartmentIgnoreCase(d.getName()))).toList();
        List<EmployeeResponseDTO> recent=employees.findTop5ByOrderByDateOfJoiningDesc().stream().map(employeeService::toResponse).toList();
        int range=Math.max(1,Math.min(months,12));
        YearMonth current=YearMonth.now();
        List<JoiningStatistic> joins=new ArrayList<>();
        for(int offset=range-1;offset>=0;offset--){ YearMonth month=current.minusMonths(offset); LocalDate start=month.atDay(1), end=month.atEndOfMonth(); joins.add(new JoiningStatistic(month.toString(),employees.countByDateOfJoiningBetween(start,end))); }
        LocalDate today=LocalDate.now();
        return new DashboardResponse(total,active,total-active,departments.count(),distribution,recent,joins,
                attendanceRepository.countByAttendanceDateAndStatus(today,AttendanceStatus.PRESENT),
                attendanceRepository.countByAttendanceDateAndStatus(today,AttendanceStatus.ABSENT),
                attendanceRepository.countByAttendanceDateAndStatus(today,AttendanceStatus.HALF_DAY),
                leaveRequests.countByStatus(LeaveStatus.PENDING),accounts.countByEnabled(true),accounts.countByEnabled(false));
    }

    @Transactional(readOnly=true)
    public PersonalDashboardResponse personal(Jwt jwt) {
        UserRole role = accessPolicy.role(jwt);
        if (role != UserRole.MANAGER && role != UserRole.EMPLOYEE) {
            throw new AccessDeniedException("The personal dashboard is available to Managers and Employees.");
        }
        Long ownId = accessPolicy.employeeId(jwt);
        if (ownId == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Your account is not linked to an employee record. Ask an administrator to link your account.");
        }
        var employee = employees.findById(ownId).orElseThrow(() ->
                new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Your employee record is unavailable. Ask an administrator to review your account link."));
        var visible=accessPolicy.visibleEmployeeIds(jwt);
        int teamSize=role==UserRole.MANAGER&&visible!=null?Math.max(0,visible.size()-1):0;
        var month=YearMonth.now(); var records=attendance.monthly(null,month.getYear(),month.getMonthValue()).stream()
                .filter(record->visible==null||visible.contains(record.employeeId())).toList();
        int present=(int)records.stream().filter(r->r.status()==AttendanceStatus.PRESENT).count();
        int absent=(int)records.stream().filter(r->r.status()==AttendanceStatus.ABSENT).count();
        int half=(int)records.stream().filter(r->r.status()==AttendanceStatus.HALF_DAY).count();
        LocalDate today=LocalDate.now(); LocalDate cursor=month.atDay(1);int working=0;
        while(!cursor.isAfter(today)&&cursor.getMonthValue()==month.getMonthValue()){if(cursor.getDayOfWeek().getValue()<6)working++;cursor=cursor.plusDays(1);}
        var scopedRequests=leaveService.requests(null).stream().filter(r->visible==null||visible.contains(r.employeeId())).toList();
        var approvals=role==UserRole.MANAGER?scopedRequests.stream().filter(r->r.status()==LeaveStatus.PENDING&&java.util.Objects.equals(r.approverEmployeeId(),ownId)).toList():List.<com.tushar.employee_management.dto.LeaveRequestResponse>of();
        int pending=role==UserRole.MANAGER?approvals.size():(int)scopedRequests.stream().filter(r->r.status()==LeaveStatus.PENDING).count();
        int approvedLeaveDays=(int)scopedRequests.stream().filter(r->r.status()==LeaveStatus.APPROVED&&r.startDate().getMonthValue()==month.getMonthValue()&&r.startDate().getYear()==month.getYear()).mapToLong(r->java.time.temporal.ChronoUnit.DAYS.between(r.startDate(),r.endDate())+1).sum();
        var balances=role==UserRole.EMPLOYEE?leaveService.balances(ownId,LocalDate.now().getYear()):List.<com.tushar.employee_management.dto.LeaveBalanceResponse>of();
        int attendanceDenominator=working*(role==UserRole.MANAGER?teamSize+1:1);
        double percent=attendanceDenominator==0?0:Math.min(100.0,(present+half*0.5)*100.0/attendanceDenominator);
        return new PersonalDashboardResponse(role.name(),employee.getName(),ownId,teamSize,present,absent,half,approvedLeaveDays,working,percent,pending,balances,approvals);
    }
}
