package com.tushar.employee_management.dto;

import java.util.List;

public record DashboardResponse(long totalEmployees, long activeEmployees, long inactiveEmployees, long totalDepartments, List<DepartmentDistribution> departmentDistribution, List<EmployeeResponseDTO> recentEmployees, List<JoiningStatistic> joiningStatistics, long presentToday, long absentToday, long halfDayToday, long pendingLeaveRequests, long activeAccounts, long disabledAccounts) { }
