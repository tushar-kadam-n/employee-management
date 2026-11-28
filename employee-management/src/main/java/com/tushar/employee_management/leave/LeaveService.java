package com.tushar.employee_management.leave;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.tushar.employee_management.dto.LeaveBalanceResponse;
import com.tushar.employee_management.dto.LeaveRequestInput;
import com.tushar.employee_management.dto.LeaveRequestResponse;
import com.tushar.employee_management.dto.LeaveTypeResponse;
import com.tushar.employee_management.employee.BusinessConflictException;
import com.tushar.employee_management.employee.Employee;
import com.tushar.employee_management.employee.EmployeeNotFoundException;
import com.tushar.employee_management.employee.EmployeeRepository;
import com.tushar.employee_management.employee.EmployeeValidationException;

@Service
public class LeaveService {
    private final LeaveRequestRepository requests;
    private final LeaveTypeRepository types;
    private final LeaveBalanceRepository balances;
    private final EmployeeRepository employees;
    public LeaveService(LeaveRequestRepository requests, LeaveTypeRepository types, LeaveBalanceRepository balances, EmployeeRepository employees) { this.requests=requests; this.types=types; this.balances=balances; this.employees=employees; }

    @Transactional(readOnly = true) public List<LeaveTypeResponse> types() { return types.findAll().stream().map(t -> new LeaveTypeResponse(t.getId(),t.getName(),t.getAnnualAllowance())).toList(); }
    @Transactional(readOnly = true) public List<LeaveRequestResponse> requests(Long employeeId) { return (employeeId==null?requests.findAllByOrderByRequestedAtDesc():requests.findByEmployee_IdOrderByRequestedAtDesc(employeeId)).stream().map(this::map).toList(); }

    @Transactional
    public LeaveRequestResponse apply(LeaveRequestInput input, String submittedBy) {
        if (input.endDate().isBefore(input.startDate())) throw new EmployeeValidationException("Leave end date must be on or after start date");
        if (requests.existsByEmployee_IdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(input.employeeId(),LeaveStatus.PENDING,input.endDate(),input.startDate()) || requests.existsByEmployee_IdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(input.employeeId(),LeaveStatus.APPROVED,input.endDate(),input.startDate())) throw new BusinessConflictException("Leave dates overlap an existing pending or approved request");
        Employee employee=employees.findById(input.employeeId()).orElseThrow(() -> new EmployeeNotFoundException("Employee not found"));
        LeaveType type=types.findById(input.leaveTypeId()).orElseThrow(() -> new EmployeeNotFoundException("Leave type not found"));
        LeaveRequest request=new LeaveRequest(); request.setEmployee(employee); request.setLeaveType(type); request.setStartDate(input.startDate()); request.setEndDate(input.endDate()); request.setReason(input.reason().trim()); request.setStatus(LeaveStatus.PENDING); request.setRequestedAt(LocalDate.now()); request.setSubmittedAt(LocalDateTime.now()); request.setSubmittedBy(submittedBy); request.setApprover(employee.getReportingManager());
        return map(requests.save(request));
    }

    @Transactional
    public LeaveRequestResponse decide(Long id, LeaveStatus status, String reason, String decidedBy) {
        if (status==LeaveStatus.PENDING) throw new EmployeeValidationException("A leave request can only be approved or rejected");
        if (status!=LeaveStatus.APPROVED&&status!=LeaveStatus.REJECTED) throw new EmployeeValidationException("Choose approved or rejected as the decision");
        LeaveRequest request=requests.findById(id).orElseThrow(() -> new EmployeeNotFoundException("Leave request not found"));
        if (request.getStatus()!=LeaveStatus.PENDING) throw new BusinessConflictException("Only pending leave requests can be reviewed");
        if (status==LeaveStatus.APPROVED) {
            int year=request.getStartDate().getYear();
            LeaveBalance balance=ensureBalance(request.getEmployee(),request.getLeaveType(),year);
            double days=ChronoUnit.DAYS.between(request.getStartDate(),request.getEndDate())+1;
            if (balance.getRemaining()<days) throw new BusinessConflictException("Insufficient leave balance");
            balance.setUsed(balance.getUsed()+days); balances.save(balance);
        }
        if(status==LeaveStatus.REJECTED&&(reason==null||reason.isBlank())) throw new EmployeeValidationException("A reason is required when rejecting a leave request");
        request.setDecisionReason(reason==null||reason.isBlank()?null:reason.trim());
        request.setDecidedBy(decidedBy); request.setDecidedAt(LocalDateTime.now());
        request.setStatus(status); return map(requests.save(request));
    }

    @Transactional
    public void cancel(Long id,Long actorId,boolean mayCancelForOthers){
        LeaveRequest request=requests.findById(id).orElseThrow(()->new EmployeeNotFoundException("Leave request not found"));
        if(!mayCancelForOthers&&!request.getEmployee().getId().equals(actorId))throw new org.springframework.security.access.AccessDeniedException("You can only cancel your own leave request");
        if(request.getStatus()!=LeaveStatus.PENDING)throw new BusinessConflictException("Only pending leave requests can be cancelled");
        request.setStatus(LeaveStatus.CANCELLED);requests.save(request);
    }

    @Transactional
    public List<LeaveBalanceResponse> balances(Long employeeId, Integer requestedYear) {
        int year=requestedYear==null?LocalDate.now().getYear():requestedYear;
        Employee employee=employees.findById(employeeId).orElseThrow(() -> new EmployeeNotFoundException("Employee not found"));
        return types.findAll().stream().map(type -> toBalance(ensureBalance(employee,type,year))).toList();
    }

    private LeaveBalance ensureBalance(Employee employee, LeaveType type, int year) {
        return balances.findByEmployee_IdAndLeaveType_IdAndLeaveYear(employee.getId(),type.getId(),year).orElseGet(() -> {
            LeaveBalance balance=new LeaveBalance(); balance.setEmployee(employee); balance.setLeaveType(type); balance.setLeaveYear(year); balance.setEntitled(type.getAnnualAllowance()); return balances.save(balance);
        });
    }
    private LeaveBalanceResponse toBalance(LeaveBalance b) { return new LeaveBalanceResponse(b.getEmployee().getId(),b.getLeaveType().getId(),b.getLeaveType().getName(),b.getLeaveYear(),b.getEntitled(),b.getUsed(),b.getRemaining()); }
    private LeaveRequestResponse map(LeaveRequest r) { Employee approver=r.getApprover(); return new LeaveRequestResponse(r.getId(),r.getEmployee().getId(),r.getEmployee().getName(),r.getLeaveType().getId(),r.getLeaveType().getName(),r.getStartDate(),r.getEndDate(),r.getReason(),r.getStatus(),r.getRequestedAt(),r.getDecisionReason(),r.getSubmittedBy(),r.getSubmittedAt(),approver==null?null:approver.getId(),approver==null?null:approver.getName(),r.getStatus()==LeaveStatus.PENDING?(approver==null?"HR/Admin":approver.getName()):null,r.getDecidedBy(),r.getDecidedAt()); }
}
