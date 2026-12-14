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
  firstName: string
  lastName: string
  emailVerified: boolean
  mobileVerified: boolean
  profileImageUrl: string | null
  dateOfBirth: string | null
  gender: string | null
  reportingManagerName: string | null
}

export interface UserAccount {
  id: number
  email: string
  role: UserRole
  enabled: boolean
  createdAt: string
  lastLoginAt: string | null
  employeeId: number | null
  emailVerified: boolean
  mobileVerified: boolean
  setupRequired: boolean
}

export interface LoginResponse {
  accessToken: string
  tokenType: 'Bearer'
  expiresIn: number
  user: CurrentUser
}
