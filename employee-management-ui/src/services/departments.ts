import { api } from './api'
import type { Department, DepartmentInput } from '../types/modules'
export async function getDepartments():Promise<Department[]>{return (await api.get<Department[]>('/departments')).data}
export async function createDepartment(input:DepartmentInput):Promise<Department>{return (await api.post<Department>('/departments',input)).data}
export async function updateDepartment(id:number,input:DepartmentInput):Promise<Department>{return (await api.put<Department>(`/departments/${id}`,input)).data}
export async function deleteDepartment(id:number):Promise<void>{await api.delete(`/departments/${id}`)}
