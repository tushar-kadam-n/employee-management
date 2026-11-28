import { api } from './api'
import type { Attendance, AttendanceStatus } from '../types/modules'
export async function getAttendance(date?:string):Promise<Attendance[]>{return (await api.get<Attendance[]>('/attendance',{params:date?{date}:{}})).data}
export async function getMonthlyAttendance(year:number,month:number,employeeId?:number):Promise<Attendance[]>{return (await api.get<Attendance[]>('/attendance/monthly',{params:{year,month,employeeId}})).data}
export async function checkIn(employeeId:number):Promise<Attendance>{return (await api.post<Attendance>('/attendance/check-in',{employeeId})).data}
export async function checkOut(employeeId:number):Promise<Attendance>{return (await api.post<Attendance>('/attendance/check-out',{employeeId})).data}
export async function recordAttendance(employeeId:number,attendanceDate:string,status:AttendanceStatus):Promise<Attendance>{return (await api.put<Attendance>('/attendance/record',{employeeId,attendanceDate,status})).data}
