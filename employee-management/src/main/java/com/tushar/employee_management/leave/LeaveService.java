package com.tushar.employee_management.leave;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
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

    public LeaveService(LeaveRequestRepository requests, LeaveTypeRepository types,
            LeaveBalanceRepository balances, EmployeeRepository employees) {
        this.requests = requests;
        this.types = types;
        this.balances = balances;
        this.employees = employees;
    }

    @Transactional(readOnly = true)
    public List<LeaveTypeResponse> types() {
        return types.findAll().stream()
                .map(type -> new LeaveTypeResponse(type.getId(), type.getName(), type.getAnnualAllowance()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LeaveRequestResponse> requests(Long employeeId) {
        return (employeeId == null ? requests.findAllByOrderByRequestedAtDesc()
                : requests.findByEmployee_IdOrderByRequestedAtDesc(employeeId)).stream()
                .map(this::map)
                .toList();
    }

    @Transactional
    public LeaveRequestResponse apply(LeaveRequestInput input, String submittedBy) {
        validateDateRange(input);

        // Serialize all leave mutations for this employee without adding schema state.
        Employee employee = employees.lockById(input.employeeId())
                .orElseThrow(() -> new EmployeeNotFoundException("Employee not found"));
        if (hasOverlappingRequest(input)) {
            throw new BusinessConflictException("Leave dates overlap an existing pending or approved request");
        }

        LeaveType type = types.findById(input.leaveTypeId())
                .orElseThrow(() -> new EmployeeNotFoundException("Leave type not found"));
        int year = input.startDate().getYear();
        LeaveBalance balance = ensureBalanceForUpdate(employee, type, year);
        long requestedDays = requestedDays(input.startDate(), input.endDate());
        if (requestedDays > balance.getRemaining()) {
            throw insufficientBalance(balance.getRemaining(), requestedDays);
        }

        LeaveRequest request = new LeaveRequest();
        request.setEmployee(employee);
        request.setLeaveType(type);
        request.setStartDate(input.startDate());
        request.setEndDate(input.endDate());
        request.setReason(input.reason().trim());
        request.setStatus(LeaveStatus.PENDING);
        request.setRequestedAt(LocalDate.now());
        request.setSubmittedAt(LocalDateTime.now());
        request.setSubmittedBy(submittedBy);
        request.setApprover(employee.getReportingManager());
        return map(requests.save(request));
    }

    @Transactional
    public LeaveRequestResponse decide(Long id, LeaveStatus status, String reason, String decidedBy) {
        if (status == null) throw new EmployeeValidationException("Choose approved or rejected as the decision");
        if (status == LeaveStatus.PENDING) {
            throw new EmployeeValidationException("A leave request can only be approved or rejected");
        }
        if (status != LeaveStatus.APPROVED && status != LeaveStatus.REJECTED) {
            throw new EmployeeValidationException("Choose approved or rejected as the decision");
        }
        if (status == LeaveStatus.REJECTED && (reason == null || reason.isBlank())) {
            throw new EmployeeValidationException("A reason is required when rejecting a leave request");
        }

        LeaveRequest request = requests.lockById(id)
                .orElseThrow(() -> new EmployeeNotFoundException("Leave request not found"));
        if (request.getStatus() != LeaveStatus.PENDING) {
            throw new BusinessConflictException("Only pending leave requests can be reviewed");
        }

        Employee employee = employees.lockById(request.getEmployee().getId())
                .orElseThrow(() -> new EmployeeNotFoundException("Employee not found"));
        if (status == LeaveStatus.APPROVED) {
            LocalDate startDate = request.getStartDate();
            LocalDate endDate = request.getEndDate();
            if (startDate == null || endDate == null || endDate.isBefore(startDate)) {
                throw new EmployeeValidationException("The leave request has an invalid date range");
            }
            LeaveBalance balance = ensureBalanceForUpdate(employee, request.getLeaveType(), startDate.getYear());
            long days = requestedDays(startDate, endDate);
            if (days > balance.getRemaining()) {
                throw insufficientBalance(balance.getRemaining(), days);
            }
            balance.setUsed(balance.getUsed() + days);
            balances.save(balance);
        }

        request.setDecisionReason(reason == null || reason.isBlank() ? null : reason.trim());
        request.setDecidedBy(decidedBy);
        request.setDecidedAt(LocalDateTime.now());
        request.setStatus(status);
        return map(requests.save(request));
    }

    @Transactional
    public void cancel(Long id, Long actorId, boolean mayCancelForOthers) {
        LeaveRequest request = requests.lockById(id)
                .orElseThrow(() -> new EmployeeNotFoundException("Leave request not found"));
        if (!mayCancelForOthers && !request.getEmployee().getId().equals(actorId)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "You can only cancel your own leave request");
        }
        employees.lockById(request.getEmployee().getId())
                .orElseThrow(() -> new EmployeeNotFoundException("Employee not found"));
        if (request.getStatus() != LeaveStatus.PENDING) {
            throw new BusinessConflictException("Only pending leave requests can be cancelled");
        }
        request.setStatus(LeaveStatus.CANCELLED);
        requests.save(request);
    }

    @Transactional
    public List<LeaveBalanceResponse> balances(Long employeeId, Integer requestedYear) {
        int year = requestedYear == null ? LocalDate.now().getYear() : requestedYear;
        if (year < 1 || year > 9999) throw new EmployeeValidationException("Leave balance year must be between 1 and 9999");
        // Balance reads may create the year's rows, so serialize them with requests and approvals.
        Employee employee = employees.lockById(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException("Employee not found"));
        return types.findAll().stream()
                .map(type -> toBalance(ensureBalance(employee, type, year)))
                .toList();
    }

    private boolean hasOverlappingRequest(LeaveRequestInput input) {
        return requests.existsByEmployee_IdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                input.employeeId(), LeaveStatus.PENDING, input.endDate(), input.startDate())
                || requests.existsByEmployee_IdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                        input.employeeId(), LeaveStatus.APPROVED, input.endDate(), input.startDate());
    }

    private void validateDateRange(LeaveRequestInput input) {
        if (input == null || input.employeeId() == null || input.leaveTypeId() == null
                || input.startDate() == null || input.endDate() == null) {
            throw new EmployeeValidationException("Employee, leave type and both leave dates are required");
        }
        if (input.endDate().isBefore(input.startDate())) {
            throw new EmployeeValidationException("Leave end date must be on or after start date");
        }
        if (requestedDays(input.startDate(), input.endDate()) <= 0) {
            throw new EmployeeValidationException("Leave duration must be at least one day");
        }
        if (input.reason() == null || input.reason().isBlank()) {
            throw new EmployeeValidationException("A reason is required for a leave request");
        }
    }

    private long requestedDays(LocalDate start, LocalDate end) {
        // Preserve the current policy: every calendar date in the inclusive range counts.
        return ChronoUnit.DAYS.between(start, end) + 1;
    }

    private BusinessConflictException insufficientBalance(double available, long requested) {
        return new BusinessConflictException(String.format(Locale.ROOT,
                "Insufficient leave balance. Available: %s days. Requested: %s days.",
                formatDays(available), requested));
    }

    private String formatDays(double days) {
        return days == Math.rint(days) ? Long.toString((long) days) : Double.toString(days);
    }

    private LeaveBalance ensureBalanceForUpdate(Employee employee, LeaveType type, int year) {
        return balances.lockForEmployeeAndTypeAndYear(employee.getId(), type.getId(), year)
                .orElseGet(() -> {
                    LeaveBalance balance = new LeaveBalance();
                    balance.setEmployee(employee);
                    balance.setLeaveType(type);
                    balance.setLeaveYear(year);
                    balance.setEntitled(type.getAnnualAllowance());
                    return balances.save(balance);
                });
    }

    private LeaveBalance ensureBalance(Employee employee, LeaveType type, int year) {
        return balances.findByEmployee_IdAndLeaveType_IdAndLeaveYear(employee.getId(), type.getId(), year)
                .orElseGet(() -> {
                    LeaveBalance balance = new LeaveBalance();
                    balance.setEmployee(employee);
                    balance.setLeaveType(type);
                    balance.setLeaveYear(year);
                    balance.setEntitled(type.getAnnualAllowance());
                    return balances.save(balance);
                });
    }

    private LeaveBalanceResponse toBalance(LeaveBalance balance) {
        return new LeaveBalanceResponse(balance.getEmployee().getId(), balance.getLeaveType().getId(),
                balance.getLeaveType().getName(), balance.getLeaveYear(), balance.getEntitled(),
                balance.getUsed(), balance.getRemaining());
    }

    private LeaveRequestResponse map(LeaveRequest request) {
        Employee approver = request.getApprover();
        return new LeaveRequestResponse(request.getId(), request.getEmployee().getId(),
                request.getEmployee().getName(), request.getLeaveType().getId(), request.getLeaveType().getName(),
                request.getStartDate(), request.getEndDate(), request.getReason(), request.getStatus(),
                request.getRequestedAt(), request.getDecisionReason(), request.getSubmittedBy(),
                request.getSubmittedAt(), approver == null ? null : approver.getId(),
                approver == null ? null : approver.getName(),
                request.getStatus() == LeaveStatus.PENDING
                        ? (approver == null ? "HR/Admin" : approver.getName()) : null,
                request.getDecidedBy(), request.getDecidedAt());
    }
}
