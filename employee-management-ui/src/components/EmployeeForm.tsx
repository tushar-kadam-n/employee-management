import { useState, type FormEvent } from 'react'
import { EmailField } from './EmailField'
import { emailValidationError } from '../utils/email'
import type { Employee, EmployeeInput } from '../types/employee'
import type { Department, Designation } from '../types/modules'

interface Props { initialEmployee: Employee | null; employees: Employee[]; departments: Department[]; designations: Designation[]; saving: boolean; onCancel: () => void; onSubmit: (input: EmployeeInput) => void }

export function EmployeeForm({ initialEmployee, employees, departments, designations, saving, onCancel, onSubmit }: Props) {
  const [values, setValues] = useState<EmployeeInput>({
    name: initialEmployee?.name ?? '', firstName: initialEmployee?.firstName ?? '', lastName: initialEmployee?.lastName ?? '', email: initialEmployee?.email ?? '',
    phoneNumber: initialEmployee?.phoneNumber ?? '', dateOfBirth: initialEmployee?.dateOfBirth ?? '', gender: initialEmployee?.gender ?? '',
    dateOfJoining: initialEmployee?.dateOfJoining ?? new Date().toISOString().slice(0,10), department: initialEmployee?.department ?? '',
    departmentId: initialEmployee?.departmentId ?? null, designation: initialEmployee?.designation ?? '', designationId: initialEmployee?.designationId ?? null,
    employmentType: initialEmployee?.employmentType ?? 'FULL_TIME', employmentStatus: initialEmployee?.employmentStatus ?? 'ACTIVE',
    reportingManagerId: initialEmployee?.reportingManagerId ?? null, address: initialEmployee?.address ?? '',
  })
  const [error, setError] = useState('')
  const [submitted, setSubmitted] = useState(false)
  const change = <K extends keyof EmployeeInput>(key: K, value: EmployeeInput[K]) => { setError(''); setValues(current => ({...current,[key]:value})) }
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setSubmitted(true)
    const firstName=values.firstName?.trim() ?? '', lastName=values.lastName?.trim() ?? ''
    const name=[firstName,lastName].filter(Boolean).join(' ')
    if (!firstName) { setError('First name is required.'); return }
    if (!values.department?.trim()) { setError('Department is required.'); return }
    const emailError = emailValidationError(values.email ?? '', false)
    if (emailError) { setError(emailError); return }
    setError('')
    onSubmit({...values,name,firstName,lastName,email:values.email?.trim().toLowerCase()})
  }
  const changeDepartment=(id:string)=>{
    const department=departments.find(item=>String(item.id)===id)
    change('departmentId',department?.id ?? null); change('department',department?.name ?? '')
    if (values.designationId && !designations.some(item=>item.id===values.designationId && (!item.departmentId || item.departmentId===department?.id))) { change('designationId',null); change('designation','') }
  }
  const departmentDesignations=designations.filter(item=>!item.departmentId || item.departmentId===values.departmentId)

  return <form className="employee-form full-form" noValidate onSubmit={submit}>
    <p className="form-intro">{initialEmployee ? 'Update this employee’s information.' : 'Create an employee record.'} Fields marked * are required.</p>
    <div className="form-grid">
      <label>First name *<input required value={values.firstName} onChange={e=>change('firstName',e.target.value)} autoFocus /></label>
      <label>Last name<input value={values.lastName} onChange={e=>change('lastName',e.target.value)} /></label>
      <EmailField value={values.email ?? ''} submitted={submitted} onChange={value=>change('email',value)} />
      <label>Phone<input type="tel" value={values.phoneNumber ?? ''} onChange={e=>change('phoneNumber',e.target.value)} /></label>
      <label>Date of birth<input type="date" value={values.dateOfBirth ?? ''} onChange={e=>change('dateOfBirth',e.target.value)} /></label>
      <label>Gender<select value={values.gender ?? ''} onChange={e=>change('gender',e.target.value)}><option value="">Select gender</option><option>Female</option><option>Male</option><option>Non-binary</option><option>Prefer not to say</option></select></label>
      <label>Date joined<input type="date" value={values.dateOfJoining ?? ''} onChange={e=>change('dateOfJoining',e.target.value)} /></label>
      <label>Department *<select required value={values.departmentId ?? ''} onChange={e=>changeDepartment(e.target.value)}><option value="">Select department</option>{departments.map(item=><option key={item.id} value={item.id}>{item.name}</option>)}</select></label>
      <label>Designation<select value={values.designationId ?? ''} onChange={e=>{const item=departmentDesignations.find(d=>String(d.id)===e.target.value);change('designationId',item?.id??null);change('designation',item?.name??'')}}><option value="">Select designation</option>{departmentDesignations.map(item=><option key={item.id} value={item.id}>{item.name}</option>)}</select></label>
      <label>Employment type<select value={values.employmentType} onChange={e=>change('employmentType',e.target.value as EmployeeInput['employmentType'])}><option value="FULL_TIME">Full-time</option><option value="PART_TIME">Part-time</option><option value="CONTRACT">Contract</option></select></label>
      <label>Status<select value={values.employmentStatus} onChange={e=>change('employmentStatus',e.target.value as EmployeeInput['employmentStatus'])}><option value="ACTIVE">Active</option><option value="INACTIVE">Inactive</option></select></label>
      <label>Reporting manager<select value={values.reportingManagerId ?? ''} onChange={e=>change('reportingManagerId',e.target.value?Number(e.target.value):null)}><option value="">No manager</option>{employees.filter(item=>item.id!==initialEmployee?.id && item.employmentStatus==='ACTIVE').map(item=><option key={item.id} value={item.id}>{item.name}</option>)}</select></label>
      <label className="form-span">Address<textarea rows={2} value={values.address ?? ''} onChange={e=>change('address',e.target.value)} /></label>
    </div>
    {error && <span className="field-error">{error}</span>}
    <div className="form-actions"><button className="button button-secondary" type="button" onClick={onCancel} disabled={saving}>Cancel</button><button className="button button-primary" type="submit" disabled={saving}>{saving?'Saving…':initialEmployee?'Save changes':'Add employee'}</button></div>
  </form>
}
