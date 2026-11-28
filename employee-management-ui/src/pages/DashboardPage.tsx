import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { getDashboardSummary } from '../services/dashboard'
import type { DashboardSummary } from '../types/modules'
import { PageFrame } from './PageFrame'
import { Icon } from '../components/Icon'

export function DashboardPage(){
  const [data,setData]=useState<DashboardSummary|null>(null); const [error,setError]=useState('')
  useEffect(()=>{getDashboardSummary().then(setData).catch(()=>setError('Dashboard data is unavailable. Check the backend connection.'))},[])
  if(error)return <PageFrame title="Dashboard"><div className="state-panel error-panel">{error}</div></PageFrame>
  if(!data)return <PageFrame title="Dashboard"><div className="state-panel"><div className="spinner"/><p>Loading dashboard…</p></div></PageFrame>
  const stats=[['Total employees',data.totalEmployees,'users'],['Active employees',data.activeEmployees,'check'],['Inactive employees',data.inactiveEmployees,'pause'],['Departments',data.totalDepartments,'building']] as const
  const maxJoin=Math.max(1,...data.joiningStatistics.map(item=>item.employeeCount))
  return <PageFrame eyebrow="OVERVIEW" title="Dashboard" description="A current view of your people and organization.">
    <div className="stat-grid">{stats.map(([label,value,icon])=><article className="stat-card" key={label}><span className="stat-icon"><Icon name={icon}/></span><div><p>{label}</p><strong>{value}</strong></div></article>)}</div>
    <div className="dashboard-grid"><section className="table-card"><div className="table-card-header"><div><h2>Department distribution</h2><p>Current employee count by department</p></div><Link className="text-link" to="/departments">Manage departments</Link></div><div className="distribution-list">{data.departmentDistribution.length===0?<div className="state-panel">No departments yet.</div>:data.departmentDistribution.map(row=><div className="distribution-row" key={row.department}><span>{row.department}</span><div className="distribution-track"><i style={{width:`${data.totalEmployees?row.employeeCount/data.totalEmployees*100:0}%`}}/></div><strong>{row.employeeCount}</strong></div>)}</div></section>
      <section className="table-card"><div className="table-card-header"><div><h2>Recent employees</h2><p>Latest joining records</p></div><Link className="text-link" to="/employees">View all</Link></div>{data.recentEmployees.length===0?<div className="state-panel">No employees yet.</div>:<div className="recent-list">{data.recentEmployees.map(employee=><Link to={`/employees/${employee.id}`} className="recent-row" key={employee.id}><span className="avatar employee-avatar">{employee.name.split(/\s+/).slice(0,2).map(part=>part[0]).join('').toUpperCase()}</span><span><strong>{employee.name}</strong><small>{employee.designation||employee.department}</small></span><time>{employee.dateOfJoining||'—'}</time></Link>)}</div>}</section>
      <section className="table-card joining-card"><div className="table-card-header"><div><h2>Employee joining</h2><p>New joiners over the past six months</p></div></div><div className="join-bars">{data.joiningStatistics.map(item=><div className="join-bar-item" key={item.month}><strong>{item.employeeCount}</strong><div className="join-bar-track"><i style={{height:`${Math.max(item.employeeCount?8:2,item.employeeCount/maxJoin*100)}%`}}/></div><span>{new Date(`${item.month}-01T00:00:00`).toLocaleDateString(undefined,{month:'short'})}</span></div>)}</div></section>
    </div>
  </PageFrame>
}
