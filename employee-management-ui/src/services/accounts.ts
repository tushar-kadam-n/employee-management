import { api } from './api'
import type { UserAccount, UserRole } from '../types/auth'
export interface AccountCreate { email:string; password:string; role:UserRole; displayName:string; employeeId:number|null }
export async function getAccounts(){return (await api.get<UserAccount[]>('/accounts')).data}
export async function createAccount(input:AccountCreate){return (await api.post<UserAccount>('/accounts',input)).data}
export async function updateAccountRole(id:number,role:UserRole){return (await api.patch<UserAccount>(`/accounts/${id}/role`,{role})).data}
export async function updateAccountStatus(id:number,enabled:boolean){return (await api.patch<UserAccount>(`/accounts/${id}/status`,{enabled})).data}
export async function updateAccountEmployee(id:number,employeeId:number|null){return (await api.patch<UserAccount>(`/accounts/${id}/employee`,{employeeId})).data}
