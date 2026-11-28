import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { getDashboardSummary, getPersonalDashboard } from '../services/dashboard'
import type { DashboardSummary, PersonalDashboard } from '../types/modules'
import { PageFrame } from './PageFrame'
import { Icon } from '../components/Icon'
import { useAuth } from '../contexts/AuthContext'

export function DashboardPage(){
  const {user}=useAuth()
  const [data,setData]=useState<DashboardSummary|null>(null)
  const [personal,setPersonal]=useState<PersonalDashboard|null>(null)
  const [error,setError]=useState('');const [loading,setLoading]=useState(true)
  const refresh=useCallback(async()=>{setLoading(true);setError('');try{if(user?.role==='ADMIN'||user?.role==='HR')setData(await getDashboardSummary());else setPersonal(await getPersonalDashboard())}catch(reason){setError('Dashboard data is unavailable. Check your account access and backend connection.')}finally{setLoading(false)}},[user?.role])
  useEffect(()=>{void refresh()},[refresh])
  if(loading)return <PageFrame title="Dashboard"><div className="state-panel"><div className="spinner"/><p>Loading dashboard…</p></div></PageFrame>
  if(error)return <PageFrame title="Dashboard"><div className="state-panel error-panel"><p>{error}</p><button className="button button-secondary" onClick={()=>void refresh()}>Try again</button></div></PageFrame>
  if(user?.role==='ADMIN'||user?.role==='HR')return data?<OrganizationDashboard data={data}/>:null
  return personal?<PersonalDashboardView data={personal}/>:null
}

function OrganizationDashboard({data}:{data:DashboardSummary}){
  const stats=[['Total employees',data.totalEmployees,'users'],['Active employees',data.activeEmployees,'check'],['Inactive employees',data.inactiveEmployees,'pause'],['Departments',data.totalDepartments,'building'],['Present today',data.presentToday,'clock'],['Absent today',data.absentToday,'pause'],['Half days today',data.halfDayToday,'clock'],['Pending leave',data.pendingLeaveRequests,'plane'],['Enabled accounts',data.activeAccounts,'user'],['Disabled accounts',data.disabledAccounts,'user']] as const
  const maxJoin=Math.max(1,...data.joiningStatistics.map(item=>item.employeeCount))
  return <PageFrame eyebrow="OVERVIEW" title="Dashboard" description="A current view of your people and organization.">
    <div className="stat-grid">{stats.map(([label,value,icon])=><article className="stat-card" key={label}><span className="stat-icon"><Icon name={icon}/></span><div><p>{label}</p><strong>{value}</strong></div></article>)}</div>
    <div className="dashboard-grid"><section className="table-card"><div className="table-card-header"><div><h2>Department distribution</h2><p>Current employee count by department</p></div><Link className="text-link" to="/departments">Manage departments</Link></div><div className="distribution-list">{data.departmentDistribution.length===0?<div className="state-panel">No departments yet.</div>:data.departmentDistribution.map(row=><div className="distribution-row" key={row.department}><span>{row.department}</span><div className="distribution-track"><i style={{width:`${data.totalEmployees?row.employeeCount/data.totalEmployees*100:0}%`}}/></div><strong>{row.employeeCount}</strong></div>)}</div></section>
      <section className="table-card"><div className="table-card-header"><div><h2>Recent employees</h2><p>Latest joining records</p></div><Link className="text-link" to="/employees">View all</Link></div>{data.recentEmployees.length===0?<div className="state-panel">No employees yet.</div>:<div className="recent-list">{data.recentEmployees.map(employee=><Link to={`/employees/${employee.id}`} className="recent-row" key={employee.id}><span className="avatar employee-avatar">{employee.name.split(/\s+/).slice(0,2).map(part=>part[0]).join('').toUpperCase()}</span><span><strong>{employee.name}</strong><small>{employee.designation||employee.department}</small></span><time>{employee.dateOfJoining||'—'}</time></Link>)}</div>}</section>
      <section className="table-card joining-card"><div className="table-card-header"><div><h2>Employee joining</h2><p>New joiners over the past six months</p></div></div><div className="join-bars">{data.joiningStatistics.map(item=><div className="join-bar-item" key={item.month}><strong>{item.employeeCount}</strong><div className="join-bar-track"><i style={{height:`${Math.max(item.employeeCount?8:2,item.employeeCount/maxJoin*100)}%`}}/></div><span>{new Date(`${item.month}-01T00:00:00`).toLocaleDateString(undefined,{month:'short'})}</span></div>)}</div></section>
    </div>
  </PageFrame>
}

function PersonalDashboardView({data}:{data:PersonalDashboard}){
  const manager=data.role==='MANAGER'
  const {user}=useAuth()
  const stats=manager?[["Team members",data.teamMembers,"users"],["Pending approvals",data.pendingApprovals.length,"plane"],["Team attendance",`${data.attendancePercent.toFixed(0)}%`,"clock"]] as const:[["Present days",data.presentDays,"check"],["Pending leave",data.pendingLeaves,"plane"],["Attendance",`${data.attendancePercent.toFixed(0)}%`,"clock"]] as const
  return <PageFrame eyebrow={manager?'TEAM OVERVIEW':'PERSONAL OVERVIEW'} title="Dashboard" description={manager?`Team status for ${data.employeeName}.`:`Your attendance and leave at a glance.`}>
    <div className="stat-grid">{stats.map(([label,value,icon])=><article className="stat-card" key={label}><span className="stat-icon"><Icon name={icon}/></span><div><p>{label}</p><strong>{value}</strong></div></article>)}</div>
    {!manager&&<section className="table-card dashboard-verification"><span>Email: {user?.emailVerified?'Verified':'Verification pending'}</span><span>Mobile: {user?.mobileVerified?'Verified':'Verification pending'}</span><Link className="text-link" to="/profile">Review profile</Link></section>}
    <div className="dashboard-grid personal-dashboard-grid">
      <section className="table-card"><div className="table-card-header"><div><h2>{manager?'This month for your team':'This month'}</h2><p>{data.workingDays} working days recorded so far</p></div><Link className="text-link" to="/attendance">Open attendance</Link></div><div className="personal-attendance-stats"><span><strong>{data.presentDays}</strong> present</span><span><strong>{data.halfDays}</strong> half days</span><span><strong>{data.absentDays}</strong> absent</span><span><strong>{data.approvedLeaveDays}</strong> leave days</span></div></section>
      {manager?<section className="table-card"><div className="table-card-header"><div><h2>Pending team requests</h2><p>{data.pendingApprovals.length} awaiting review</p></div><Link className="text-link" to="/leave">Review leave</Link></div>{data.pendingApprovals.length===0?<div className="state-panel">No pending team approvals.</div>:<div className="recent-list">{data.pendingApprovals.slice(0,5).map(request=><div className="recent-row" key={request.id}><span className="avatar employee-avatar">{request.employeeName.split(/\s+/).map(part=>part[0]).slice(0,2).join('')}</span><span><strong>{request.employeeName}</strong><small>{request.leaveType} · {request.startDate} – {request.endDate}</small></span><span className="status-pill status-pending">Pending</span></div>)}</div>}</section>:<section className="table-card"><div className="table-card-header"><div><h2>Leave balance</h2><p>Available days for this year</p></div><Link className="text-link" to="/leave">Manage leave</Link></div>{data.leaveBalances.length===0?<div className="state-panel">No leave balances available.</div>:<div className="leave-type-list">{data.leaveBalances.map(balance=><div key={balance.leaveTypeId}><span>{balance.leaveType}</span><strong>{balance.remaining} days remaining</strong></div>)}</div>}</section>}
    </div>
  </PageFrame>
}
