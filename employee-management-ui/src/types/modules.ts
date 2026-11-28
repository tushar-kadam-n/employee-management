import type { Employee } from './employee'

export interface Department { id:number; name:string; description:string|null; managerId:number|null; managerName:string|null; employeeCount:number }
export interface DepartmentInput { name:string; description?:string; managerId?:number|null }
export interface Designation { id:number; name:string; description:string|null; departmentId:number|null; departmentName:string|null; employeeCount:number }
export interface DesignationInput { name:string; description?:string; departmentId?:number|null }
export type AttendanceStatus = 'PRESENT'|'ABSENT'|'HALF_DAY'
export interface Attendance { id:number; employeeId:number; employeeName:string; attendanceDate:string; checkIn:string|null; checkOut:string|null; status:AttendanceStatus }
export type LeaveStatus = 'PENDING'|'APPROVED'|'REJECTED'|'CANCELLED'
export interface LeaveType { id:number; name:string; annualAllowance:number }
export interface LeaveBalance { employeeId:number; leaveTypeId:number; leaveType:string; leaveYear:number; entitled:number; used:number; remaining:number }
export interface LeaveRequest { id:number; employeeId:number; employeeName:string; leaveTypeId:number; leaveType:string; startDate:string; endDate:string; reason:string; status:LeaveStatus; requestedAt:string; decisionReason:string|null; submittedBy:string|null; submittedAt:string|null; approverEmployeeId:number|null; approverName:string|null; pendingApprovalFrom:string|null; decidedBy:string|null; decidedAt:string|null }
export interface DashboardSummary { totalEmployees:number; activeEmployees:number; inactiveEmployees:number; totalDepartments:number; departmentDistribution:{department:string;employeeCount:number}[]; recentEmployees:Employee[]; joiningStatistics:{month:string;employeeCount:number}[]; presentToday:number; absentToday:number; halfDayToday:number; pendingLeaveRequests:number; activeAccounts:number; disabledAccounts:number }
export interface PersonalDashboard { role:'ADMIN'|'HR'|'MANAGER'|'EMPLOYEE'; employeeName:string; employeeId:number; teamMembers:number; presentDays:number; absentDays:number; halfDays:number; approvedLeaveDays:number; workingDays:number; attendancePercent:number; pendingLeaves:number; leaveBalances:LeaveBalance[]; pendingApprovals:LeaveRequest[] }
