export interface Employee {
  id: number
  name: string
  department: string
  firstName: string
  lastName: string
  email: string | null
  phoneNumber: string | null
  dateOfBirth: string | null
  gender: string | null
  dateOfJoining: string | null
  departmentId: number | null
  designation: string | null
  designationId: number | null
  employmentType: 'FULL_TIME' | 'PART_TIME' | 'CONTRACT'
  employmentStatus: 'ACTIVE' | 'INACTIVE'
  reportingManagerId: number | null
  reportingManagerName: string | null
  address: string | null
}

export interface EmployeeInput {
  name: string
  department: string
  firstName?: string
  lastName?: string
  email?: string
  phoneNumber?: string
  dateOfBirth?: string
  gender?: string
  dateOfJoining?: string
  departmentId?: number | null
  designation?: string
  designationId?: number | null
  employmentType?: Employee['employmentType']
  employmentStatus?: Employee['employmentStatus']
  reportingManagerId?: number | null
  address?: string
}
