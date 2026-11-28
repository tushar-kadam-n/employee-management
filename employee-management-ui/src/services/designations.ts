import { api } from './api'
import type { Designation, DesignationInput } from '../types/modules'
export async function getDesignations():Promise<Designation[]>{return (await api.get<Designation[]>('/designations')).data}
export async function createDesignation(input:DesignationInput):Promise<Designation>{return (await api.post<Designation>('/designations',input)).data}
export async function updateDesignation(id:number,input:DesignationInput):Promise<Designation>{return (await api.put<Designation>(`/designations/${id}`,input)).data}
export async function deleteDesignation(id:number):Promise<void>{await api.delete(`/designations/${id}`)}
