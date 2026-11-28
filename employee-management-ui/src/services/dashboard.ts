import { api } from './api'
import type { DashboardSummary, PersonalDashboard } from '../types/modules'
export async function getDashboardSummary(months=6):Promise<DashboardSummary>{return (await api.get<DashboardSummary>('/dashboard/summary',{params:{months}})).data}
export async function getPersonalDashboard():Promise<PersonalDashboard>{return (await api.get<PersonalDashboard>('/dashboard/personal')).data}
