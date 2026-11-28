import { api } from './api'
import type { CurrentUser, LoginResponse } from '../types/auth'

export async function login(email: string, password: string): Promise<LoginResponse> {
  return (await api.post<LoginResponse>('/auth/login', { email, password })).data
}

export async function refreshSession(): Promise<LoginResponse> {
  return (await api.post<LoginResponse>('/auth/refresh', {})).data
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

export async function requestPasswordReset(email: string): Promise<string> {
  return (await api.post<{ message: string }>('/auth/forgot-password', { email })).data.message
}
export async function resetPassword(token: string, newPassword: string): Promise<string> {
  return (await api.post<{ message: string }>('/auth/reset-password', { token, newPassword })).data.message
}
export async function setupAccount(token: string, newPassword: string): Promise<string> {
  return (await api.post<{ message: string }>('/auth/setup-account', { token, newPassword })).data.message
}
export async function verifyEmail(token: string): Promise<string> {
  return (await api.post<{ message: string }>('/auth/verify-email', { token })).data.message
}
export async function requestEmailVerification(email: string): Promise<string> {
  return (await api.post<{ message: string }>('/auth/verification/request', { email })).data.message
}
export async function requestMobileVerification(phoneNumber: string): Promise<string> {
  return (await api.post<{ message: string }>('/profile/mobile-verification/request', { phoneNumber })).data.message
}
export async function confirmMobileVerification(code: string): Promise<string> {
  return (await api.post<{ message: string }>('/profile/mobile-verification/confirm', { code })).data.message
}
export async function getProfileImage(): Promise<Blob> {
  return (await api.get<Blob>('/profile/image', { responseType: 'blob' })).data
}
export async function uploadProfileImage(file: File): Promise<void> {
  const form = new FormData(); form.append('image', file)
  await api.post('/profile/image', form)
}
export async function removeProfileImage(): Promise<void> { await api.delete('/profile/image') }
