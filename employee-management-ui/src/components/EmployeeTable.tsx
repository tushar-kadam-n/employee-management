import { useEffect, useMemo, useState } from 'react'
import { Icon } from './Icon'
import type { Employee } from '../types/employee'
import { filterEmployees, paginateEmployees } from '../utils/filterEmployees'
import { Link } from 'react-router-dom'

interface Props { employees: Employee[]; loading: boolean; canManage: boolean; onEdit: (employee: Employee) => void; onDelete: (employee: Employee) => void; onStatusChange: (employee:Employee)=>void }

export function EmployeeTable({ employees, loading, canManage, onEdit, onDelete, onStatusChange }: Props) {
  const [search, setSearch] = useState('')
  const [department, setDepartment] = useState('all')
  const [designation, setDesignation] = useState('all')
  const [status, setStatus] = useState('all')
  const [sort, setSort] = useState('name-asc')
  const [page, setPage] = useState(1)
  const departments = useMemo(
    () => [...new Set(employees.map((employee) => employee.department))].sort((a, b) => a.localeCompare(b)),
    [employees],
  )
  const filteredEmployees = useMemo(
    () => filterEmployees(employees, search, department).filter(employee=>(designation==='all'||employee.designation===designation)&&(status==='all'||employee.employmentStatus===status)).sort((a,b)=>{
      const [field,direction]=sort.split('-')
      const left=field==='dateOfJoining'?(a.dateOfJoining??'') : field==='department'?a.department : a.name
      const right=field==='dateOfJoining'?(b.dateOfJoining??'') : field==='department'?b.department : b.name
      return left.localeCompare(right)*(direction==='desc'?-1:1)
    }),
    [employees, search, department, designation, status, sort],
  )
  const pagination = useMemo(() => paginateEmployees(filteredEmployees, page, 5), [filteredEmployees, page])

  useEffect(() => {
    if (department !== 'all' && !departments.includes(department)) {
      setDepartment('all')
      setPage(1)
    }
  }, [department, departments])

  useEffect(() => {
    if (page !== pagination.currentPage) setPage(pagination.currentPage)
  }, [page, pagination.currentPage])

  if (loading) return <div className="state-panel"><div className="spinner" /><p>Loading employees…</p></div>
  const hasFilters = search.trim().length > 0 || department !== 'all' || designation!=='all' || status!=='all'
  return <>
    <div className="employee-filters">
      <label className="search-control"><Icon name="search" /><span className="sr-only">Search employees by name</span><input type="search" value={search} onChange={(event) => { setSearch(event.target.value); setPage(1) }} placeholder="Search by name…" /></label>
      <label className="department-control"><span className="sr-only">Filter by department</span><select value={department} onChange={(event) => { setDepartment(event.target.value); setPage(1) }}><option value="all">All Departments</option>{departments.map((item) => <option key={item} value={item}>{item}</option>)}</select></label>
      <label className="department-control"><span className="sr-only">Filter by designation</span><select value={designation} onChange={event=>{setDesignation(event.target.value);setPage(1)}}><option value="all">All Designations</option>{[...new Set(employees.map(e=>e.designation).filter((item):item is string=>Boolean(item)))].sort().map(item=><option key={item}>{item}</option>)}</select></label>
      <label className="department-control"><span className="sr-only">Filter by employment status</span><select value={status} onChange={event=>{setStatus(event.target.value);setPage(1)}}><option value="all">All Statuses</option><option value="ACTIVE">Active</option><option value="INACTIVE">Inactive</option></select></label>
      <label className="department-control sort-control"><span className="sr-only">Sort employees</span><select value={sort} onChange={event=>{setSort(event.target.value);setPage(1)}}><option value="name-asc">Name A–Z</option><option value="name-desc">Name Z–A</option><option value="department-asc">Department</option><option value="dateOfJoining-desc">Newest joined</option><option value="dateOfJoining-asc">Oldest joined</option></select></label>
    </div>
    {employees.length === 0 ? <div className="state-panel empty-state"><span className="state-icon"><Icon name="users" /></span><h3>No employees yet</h3><p>Add your first employee to start building the directory.</p></div> : filteredEmployees.length === 0 ? <div className="state-panel empty-state"><span className="state-icon"><Icon name="search" /></span><h3>No matching employees</h3><p>Adjust your search or filters and try again.</p>{hasFilters && <button className="button button-secondary clear-filters" onClick={() => { setSearch(''); setDepartment('all');setDesignation('all');setStatus('all'); setPage(1) }}>Clear filters</button>}</div> : <div className="table-scroll"><table><thead><tr><th>EMPLOYEE</th><th>DEPARTMENT</th><th>DESIGNATION</th><th>STATUS</th><th>JOINED</th>{canManage&&<th><span className="sr-only">Actions</span></th>}</tr></thead><tbody>
    {pagination.items.map((employee, index) => <tr key={employee.id}>
      <td><div className="employee-cell"><span className={`avatar employee-avatar avatar-color-${index % 5}`}>{employee.name.trim().split(/\s+/).slice(0, 2).map((part) => part[0]?.toUpperCase()).join('')}</span><span><Link className="employee-name employee-name-link" to={`/employees/${employee.id}`}>{employee.name}</Link><small className="employee-email">{employee.email||`Employee #${employee.id}`}</small></span></div></td>
      <td><span className="department-tag">{employee.department}</span></td><td>{employee.designation||'—'}</td><td><span className={`status-pill status-${employee.employmentStatus.toLowerCase()}`}>{employee.employmentStatus==='ACTIVE'?'Active':'Inactive'}</span></td><td>{employee.dateOfJoining||'—'}</td>
      {canManage&&<td><div className="row-actions"><button className="icon-button" aria-label={`Edit ${employee.name}`} title="Edit employee" onClick={() => onEdit(employee)}><Icon name="edit" /></button><button className="icon-button" aria-label={`${employee.employmentStatus==='ACTIVE'?'Deactivate':'Activate'} ${employee.name}`} title={employee.employmentStatus==='ACTIVE'?'Deactivate':'Activate'} onClick={()=>onStatusChange(employee)}><Icon name={employee.employmentStatus==='ACTIVE'?'pause':'play'}/></button><button className="icon-button danger-action" aria-label={`Delete ${employee.name}`} title="Delete employee" onClick={() => onDelete(employee)}><Icon name="trash" /></button></div></td>}
    </tr>)}
  </tbody></table></div>}
    <div className="pagination-bar" aria-label="Employee pagination">
      <span className="pagination-summary">Showing <strong>{pagination.firstItem}–{pagination.lastItem}</strong> of <strong>{pagination.totalItems}</strong> employees</span>
      <div className="pagination-controls"><button className="pagination-button" onClick={() => setPage((current) => Math.max(1, current - 1))} disabled={pagination.currentPage === 1}>Previous</button><span className="page-indicator">Page {pagination.currentPage} of {pagination.totalPages}</span><button className="pagination-button" onClick={() => setPage((current) => Math.min(pagination.totalPages, current + 1))} disabled={pagination.currentPage >= pagination.totalPages}>Next</button></div>
    </div>
  </>
}
