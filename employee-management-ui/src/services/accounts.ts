import { api } from './api'
import type { UserAccount, UserRole } from '../types/auth'
export interface AccountCreate { email:string; role:UserRole; displayName:string; employeeId:number|null }
export interface AccountProvisioningResult { account:UserAccount; setupEmailSent:boolean; message:string }
export interface SetupEmailResult { status:'SENT'|'DELIVERY_FAILED'|'THROTTLED'|'ALREADY_ACTIVATED'; message:string }
export async function getAccounts(){return (await api.get<UserAccount[]>('/accounts')).data}
export async function createAccount(input:AccountCreate){return (await api.post<AccountProvisioningResult>('/accounts',input)).data}
export async function resendAccountSetup(id:number){return (await api.post<SetupEmailResult>(`/accounts/${id}/setup-email`)).data}
export async function updateAccountRole(id:number,role:UserRole){return (await api.patch<UserAccount>(`/accounts/${id}/role`,{role})).data}
export async function updateAccountStatus(id:number,enabled:boolean){return (await api.patch<UserAccount>(`/accounts/${id}/status`,{enabled})).data}
export async function updateAccountEmployee(id:number,employeeId:number|null){return (await api.patch<UserAccount>(`/accounts/${id}/employee`,{employeeId})).data}
