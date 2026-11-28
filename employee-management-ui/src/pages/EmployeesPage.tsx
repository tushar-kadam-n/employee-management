import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { EmployeeForm } from '../components/EmployeeForm'
import { EmployeeTable } from '../components/EmployeeTable'
import { Icon } from '../components/Icon'
import { Modal } from '../components/Modal'
import { Toast } from '../components/Toast'
import { createEmployee, deleteEmployee, getEmployee, getEmployees, setEmployeeStatus, updateEmployee } from '../services/employees'
import { getDepartments } from '../services/departments'
import { getDesignations } from '../services/designations'
import type { Employee, EmployeeInput } from '../types/employee'
import type { Department, Designation } from '../types/modules'
import { PageFrame } from './PageFrame'
import { getErrorMessage } from '../utils/errors'
import { useAuth } from '../contexts/AuthContext'

export function EmployeesPage(){
  const { user } = useAuth()
  const canManage = user?.role === 'ADMIN' || user?.role === 'HR'
  const [employees,setEmployees]=useState<Employee[]>([]); const [departments,setDepartments]=useState<Department[]>([]); const [designations,setDesignations]=useState<Designation[]>([])
  const [loading,setLoading]=useState(true); const [error,setError]=useState(''); const [formOpen,setFormOpen]=useState(false); const [editing,setEditing]=useState<Employee|null>(null); const [saving,setSaving]=useState(false); const [toast,setToast]=useState<{message:string;type:'success'|'error'}|null>(null)
  const refresh=useCallback(async()=>{setLoading(true);setError('');try{const [staff,depts,roles]=await Promise.all([getEmployees(),getDepartments(),getDesignations()]);setEmployees(staff);setDepartments(depts);setDesignations(roles)}catch(e){setError(getErrorMessage(e,'Unable to load employees.'));}finally{setLoading(false)}},[])
  useEffect(()=>{void refresh()},[refresh])
  const edit=async(employee:Employee)=>{try{setEditing(await getEmployee(employee.id));setFormOpen(true)}catch(e){setToast({message:getErrorMessage(e,'Could not load employee details.'),type:'error'})}}
  const save=async(input:EmployeeInput)=>{setSaving(true);try{if(editing)await updateEmployee(editing.id,input);else await createEmployee(input);setToast({message:editing?'Employee updated.':'Employee added.',type:'success'});setFormOpen(false);await refresh()}catch(e){setToast({message:getErrorMessage(e,'Could not save employee.'),type:'error'})}finally{setSaving(false)}}
  const remove=async(employee:Employee)=>{if(!window.confirm(`Delete ${employee.name}? Employee attendance or leave records prevent permanent deletion.`))return;try{await deleteEmployee(employee.id);setToast({message:'Employee deleted.',type:'success'});await refresh()}catch(e){setToast({message:getErrorMessage(e,'Could not delete employee.'),type:'error'})}}
  const toggleStatus=async(employee:Employee)=>{const status=employee.employmentStatus==='ACTIVE'?'INACTIVE':'ACTIVE';try{await setEmployeeStatus(employee.id,status);setToast({message:`Employee ${status==='ACTIVE'?'activated':'deactivated'}.`,type:'success'});await refresh()}catch(e){setToast({message:getErrorMessage(e,'Could not update employee status.'),type:'error'})}}
  return <PageFrame eyebrow="PEOPLE DIRECTORY" title="Employees" description={canManage?"Manage employee records, roles, and employment status.":"View your team’s employee information."} action={canManage&&<button className="button button-primary" onClick={()=>{setEditing(null);setFormOpen(true)}}><Icon name="plus"/> Add employee</button>}>
    <section className="summary-card"><div className="summary-icon"><Icon name="users"/></div><div><p>Total employees</p><div className="summary-number">{loading?'—':employees.length}</div></div><span className="summary-caption">{employees.filter(e=>e.employmentStatus==='ACTIVE').length} active</span></section>
    <section className="table-card"><div className="table-card-header"><div><h2>Employee directory</h2><p>Search, filter and manage your team</p></div><span className="count-pill">{loading?'Loading':`${employees.length} total`}</span></div>
      {error?<div className="state-panel error-panel"><h3>Unable to load employee data</h3><p>{error}</p><button className="button button-secondary" onClick={()=>void refresh()}>Try again</button></div>:<EmployeeTable employees={employees} loading={loading} canManage={canManage} onEdit={employee=>void edit(employee)} onDelete={employee=>void remove(employee)} onStatusChange={employee=>void toggleStatus(employee)}/>}
    </section>
    {formOpen&&<Modal title={editing?'Edit employee':'Add employee'} onClose={()=>setFormOpen(false)}><EmployeeForm initialEmployee={editing} employees={employees} departments={departments} designations={designations} saving={saving} onCancel={()=>setFormOpen(false)} onSubmit={input=>void save(input)}/></Modal>}
    {toast&&<Toast message={toast.message} type={toast.type} onClose={()=>setToast(null)}/>}
  </PageFrame>
}

export function EmployeeDetailPage(){
  const {id}=useParams(); const navigate=useNavigate(); const [employee,setEmployee]=useState<Employee|null>(null); const [error,setError]=useState('')
  useEffect(()=>{if(id)getEmployee(Number(id)).then(setEmployee).catch(e=>setError(getErrorMessage(e,'Could not load employee details.')))},[id])
  if(error)return <PageFrame title="Employee details"><div className="state-panel error-panel">{error}<Link to="/employees">Back to employees</Link></div></PageFrame>
  if(!employee)return <PageFrame title="Employee details"><div className="state-panel"><div className="spinner"/><p>Loading employee…</p></div></PageFrame>
  const fields:[string,string|null|undefined][]=[['Employee ID',String(employee.id)],['Email',employee.email],['Phone',employee.phoneNumber],['Date of birth',employee.dateOfBirth],['Gender',employee.gender],['Date joined',employee.dateOfJoining],['Department',employee.department],['Designation',employee.designation],['Employment type',employee.employmentType.replace('_',' ')],['Status',employee.employmentStatus],['Reporting manager',employee.reportingManagerName],['Address',employee.address]]
  return <PageFrame eyebrow="EMPLOYEE RECORD" title={employee.name} description="Employee profile and employment information." action={<button className="button button-secondary" onClick={()=>navigate('/employees')}>Back to employees</button>}><section className="table-card detail-card"><div className="detail-identity"><span className="avatar detail-avatar"><Icon name="user"/></span><div><h2>{employee.name}</h2><p>{employee.designation||'Employee'} · {employee.department}</p></div></div><dl className="detail-grid">{fields.map(([label,value])=><div key={label}><dt>{label}</dt><dd>{value||'—'}</dd></div>)}</dl></section></PageFrame>
}
