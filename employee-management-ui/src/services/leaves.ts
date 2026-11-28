import { api } from './api'
import type { LeaveBalance, LeaveRequest, LeaveType } from '../types/modules'
export async function getLeaveTypes():Promise<LeaveType[]>{return (await api.get<LeaveType[]>('/leave/types')).data}
export async function getLeaveRequests(employeeId?:number):Promise<LeaveRequest[]>{return (await api.get<LeaveRequest[]>('/leave/requests',{params:employeeId?{employeeId}:{}})).data}
export async function getLeaveBalances(employeeId:number,year:number):Promise<LeaveBalance[]>{return (await api.get<LeaveBalance[]>('/leave/balances',{params:{employeeId,year}})).data}
export async function applyForLeave(input:{employeeId:number;leaveTypeId:number;startDate:string;endDate:string;reason:string}):Promise<LeaveRequest>{return (await api.post<LeaveRequest>('/leave/requests',input)).data}
export async function decideLeave(id:number,status:'APPROVED'|'REJECTED',reason?:string):Promise<LeaveRequest>{return (await api.put<LeaveRequest>(`/leave/requests/${id}/decision`,{status,reason})).data}
export async function cancelLeave(id:number):Promise<void>{await api.delete(`/leave/requests/${id}`)}
