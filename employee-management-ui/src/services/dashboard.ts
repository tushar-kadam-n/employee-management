import { api } from './api'
import type { DashboardSummary } from '../types/modules'
export async function getDashboardSummary(months=6):Promise<DashboardSummary>{return (await api.get<DashboardSummary>('/dashboard/summary',{params:{months}})).data}
