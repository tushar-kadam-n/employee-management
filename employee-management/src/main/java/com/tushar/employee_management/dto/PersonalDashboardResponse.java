package com.tushar.employee_management.dto;
import java.util.List;
public record PersonalDashboardResponse(String role, String employeeName, Long employeeId, int teamMembers,
        int presentDays, int absentDays, int halfDays, int approvedLeaveDays, int workingDays,
        double attendancePercent, int pendingLeaves, List<LeaveBalanceResponse> leaveBalances,
        List<LeaveRequestResponse> pendingApprovals) {}
