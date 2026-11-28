import type { Employee } from './employee'

export interface Department { id:number; name:string; description:string|null; managerId:number|null; managerName:string|null; employeeCount:number }
export interface DepartmentInput { name:string; description?:string; managerId?:number|null }
export interface Designation { id:number; name:string; description:string|null; departmentId:number|null; departmentName:string|null; employeeCount:number }
export interface DesignationInput { name:string; description?:string; departmentId?:number|null }
export type AttendanceStatus = 'PRESENT'|'ABSENT'|'HALF_DAY'
export interface Attendance { id:number; employeeId:number; employeeName:string; attendanceDate:string; checkIn:string|null; checkOut:string|null; status:AttendanceStatus }
export type LeaveStatus = 'PENDING'|'APPROVED'|'REJECTED'
export interface LeaveType { id:number; name:string; annualAllowance:number }
export interface LeaveBalance { employeeId:number; leaveTypeId:number; leaveType:string; leaveYear:number; entitled:number; used:number; remaining:number }
export interface LeaveRequest { id:number; employeeId:number; employeeName:string; leaveTypeId:number; leaveType:string; startDate:string; endDate:string; reason:string; status:LeaveStatus; requestedAt:string }
export interface DashboardSummary { totalEmployees:number; activeEmployees:number; inactiveEmployees:number; totalDepartments:number; departmentDistribution:{department:string;employeeCount:number}[]; recentEmployees:Employee[]; joiningStatistics:{month:string;employeeCount:number}[] }
