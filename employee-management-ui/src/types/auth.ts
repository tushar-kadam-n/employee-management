export type UserRole = 'ADMIN' | 'HR' | 'MANAGER' | 'EMPLOYEE'

export interface CurrentUser {
  id: number
  email: string
  role: UserRole
  enabled: boolean
  createdAt: string
  lastLoginAt: string | null
  employeeId: number | null
  fullName: string
  phoneNumber: string | null
  address: string | null
  department: string | null
  designation: string | null
  dateOfJoining: string | null
}

export interface LoginResponse {
  accessToken: string
  tokenType: 'Bearer'
  expiresIn: number
  user: CurrentUser
}
