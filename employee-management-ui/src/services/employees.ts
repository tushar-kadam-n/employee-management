import { api } from './api'
import type { Employee, EmployeeInput } from '../types/employee'

export interface EmployeeQuery {
  search?: string
  departmentId?: number
  designationId?: number
  status?: Employee['employmentStatus']
  sortBy?: 'name' | 'dateOfJoining' | 'department' | 'id'
  direction?: 'asc' | 'desc'
}

export async function getEmployees(query: EmployeeQuery = {}): Promise<Employee[]> {
  const { data } = await api.get<Employee[]>('/employees', { params: query })
  return data
}

export async function getEmployee(id: number): Promise<Employee> {
  const { data } = await api.get<Employee>(`/employees/${id}`)
  return data
}

export async function createEmployee(input: EmployeeInput): Promise<Employee> {
  const { data } = await api.post<Employee>('/employees', input)
  return data
}

export async function updateEmployee(id: number, input: EmployeeInput): Promise<Employee> {
  const { data } = await api.put<Employee>(`/employees/${id}`, input)
  return data
}

export async function deleteEmployee(id: number): Promise<void> {
  await api.delete<void>(`/employees/${id}`)
}

export async function setEmployeeStatus(id: number, status: Employee['employmentStatus']): Promise<Employee> {
  const { data } = await api.patch<Employee>(`/employees/${id}/status`, { status })
  return data
}
