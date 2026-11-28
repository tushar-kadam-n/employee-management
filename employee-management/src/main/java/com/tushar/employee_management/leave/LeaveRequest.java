package com.tushar.employee_management.leave;

import java.time.LocalDate;
import java.time.LocalDateTime;
import com.tushar.employee_management.employee.Employee;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

@Entity
public class LeaveRequest {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "leave_type_id", nullable = false)
    private LeaveType leaveType;
    private LocalDate startDate;
    private LocalDate endDate;
    @Column(columnDefinition = "TEXT") private String reason;
    @Enumerated(EnumType.STRING) private LeaveStatus status = LeaveStatus.PENDING;
    private LocalDate requestedAt;
    @Column(length=1000) private String decisionReason;
    @Column(length=190) private String submittedBy;
    private LocalDateTime submittedAt;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="approver_employee_id") private Employee approver;
    @Column(length=190) private String decidedBy;
    private LocalDateTime decidedAt;

    public Long getId() { return id; }
    public Employee getEmployee() { return employee; }
    public void setEmployee(Employee employee) { this.employee = employee; }
    public LeaveType getLeaveType() { return leaveType; }
    public void setLeaveType(LeaveType leaveType) { this.leaveType = leaveType; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public LeaveStatus getStatus() { return status; }
    public void setStatus(LeaveStatus status) { this.status = status; }
    public LocalDate getRequestedAt() { return requestedAt; }
    public void setRequestedAt(LocalDate requestedAt) { this.requestedAt = requestedAt; }
    public String getDecisionReason(){return decisionReason;}
    public void setDecisionReason(String decisionReason){this.decisionReason=decisionReason;}
    public String getSubmittedBy(){return submittedBy;}
    public void setSubmittedBy(String submittedBy){this.submittedBy=submittedBy;}
    public LocalDateTime getSubmittedAt(){return submittedAt;}
    public void setSubmittedAt(LocalDateTime submittedAt){this.submittedAt=submittedAt;}
    public Employee getApprover(){return approver;}
    public void setApprover(Employee approver){this.approver=approver;}
    public String getDecidedBy(){return decidedBy;}
    public void setDecidedBy(String decidedBy){this.decidedBy=decidedBy;}
    public LocalDateTime getDecidedAt(){return decidedAt;}
    public void setDecidedAt(LocalDateTime decidedAt){this.decidedAt=decidedAt;}
}
