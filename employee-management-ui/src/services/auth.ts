import { api } from './api'
import type { CurrentUser, LoginResponse } from '../types/auth'

export async function login(email: string, password: string): Promise<LoginResponse> {
  return (await api.post<LoginResponse>('/auth/login', { email, password })).data
}

export async function logout(): Promise<void> {
  await api.post('/auth/logout')
}

export async function getCurrentUser(): Promise<CurrentUser> {
  return (await api.get<CurrentUser>('/auth/me')).data
}

export async function updateProfile(input: Pick<CurrentUser, 'fullName' | 'phoneNumber' | 'address'>): Promise<CurrentUser> {
  return (await api.put<CurrentUser>('/profile', input)).data
}

export async function changePassword(currentPassword: string, newPassword: string): Promise<void> {
  await api.put('/auth/password', { currentPassword, newPassword })
}
