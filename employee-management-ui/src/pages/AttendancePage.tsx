import { useCallback, useEffect, useMemo, useState } from 'react'
import { getEmployees } from '../services/employees'
import { checkIn, checkOut, getMonthlyAttendance, recordAttendance } from '../services/attendance'
import { getLeaveRequests } from '../services/leaves'
import type { Employee } from '../types/employee'
import type { Attendance, AttendanceStatus, LeaveRequest } from '../types/modules'
import { getErrorMessage } from '../utils/errors'
import { PageFrame } from './PageFrame'
import { Toast } from '../components/Toast'
import { useAuth } from '../contexts/AuthContext'

type DayStatus = AttendanceStatus | 'LEAVE' | 'WEEKEND' | 'NO_RECORD'
type CalendarCell = { date: string | null; day: number | null }

const today = () => formatDate(new Date())

function formatDate(date: Date) {
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}

function parseDate(value: string) {
  const [year, month, day] = value.split('-').map(Number)
  return new Date(year, month - 1, day)
}

function shiftMonth(date: Date, amount: number) {
  return new Date(date.getFullYear(), date.getMonth() + amount, 1)
}

function monthCells(month: Date): CalendarCell[] {
  const count = new Date(month.getFullYear(), month.getMonth() + 1, 0).getDate()
  const leading = (new Date(month.getFullYear(), month.getMonth(), 1).getDay() + 6) % 7
  const total = Math.ceil((leading + count) / 7) * 7
  return Array.from({ length: total }, (_, index) => {
    const day = index - leading + 1
    return day < 1 || day > count
      ? { date: null, day: null }
      : { date: formatDate(new Date(month.getFullYear(), month.getMonth(), day)), day }
  })
}

function isWeekend(date: string) {
  const day = parseDate(date).getDay()
  return day === 0 || day === 6
}

function isWithin(value: string, start: string, end: string) {
  return value >= start && value <= end
}

function dayStatus(date: string, records: Map<string, Attendance>, leaveRequests: LeaveRequest[]): DayStatus {
  if (leaveRequests.some(request => request.status === 'APPROVED' && isWithin(date, request.startDate, request.endDate))) return 'LEAVE'
  const record = records.get(date)
  if (record) return record.status
  return isWeekend(date) ? 'WEEKEND' : 'NO_RECORD'
}

function statusText(status: DayStatus) {
  switch (status) {
    case 'PRESENT': return 'Present'
    case 'ABSENT': return 'Absent'
    case 'HALF_DAY': return 'Half Day'
    case 'LEAVE': return 'Leave'
    case 'WEEKEND': return 'Weekend'
    case 'NO_RECORD': return 'No record'
  }
}

function statusMark(status: DayStatus) {
  switch (status) {
    case 'PRESENT': return '✓'
    case 'ABSENT': return '×'
    case 'HALF_DAY': return '½'
    case 'LEAVE': return 'L'
    case 'WEEKEND': return '—'
    case 'NO_RECORD': return '·'
  }
}

function duration(checkIn: string | null, checkOut: string | null) {
  if (!checkIn || !checkOut) return null
  const minutes = (value: string) => {
    const [hours, mins] = value.split(':').map(Number)
    return hours * 60 + mins
  }
  const total = minutes(checkOut) - minutes(checkIn)
  if (total < 0) return null
  return `${Math.floor(total / 60)}h ${String(total % 60).padStart(2, '0')}m`
}

export function AttendancePage() {
  const { user } = useAuth()
  const [employees, setEmployees] = useState<Employee[]>([])
  const [employeeId, setEmployeeId] = useState('')
  const [month, setMonth] = useState(() => {
    const date = new Date()
    return new Date(date.getFullYear(), date.getMonth(), 1)
  })
  const [selectedDate, setSelectedDate] = useState(today)
  const [records, setRecords] = useState<Attendance[]>([])
  const [leaveRequests, setLeaveRequests] = useState<LeaveRequest[]>([])
  const [loadingEmployees, setLoadingEmployees] = useState(true)
  const [loadingCalendar, setLoadingCalendar] = useState(true)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [toast, setToast] = useState<{ message: string; type: 'success' | 'error' } | null>(null)

  useEffect(() => {
    getEmployees()
      .then(staff => {
        setEmployees(staff)
        const defaultEmployee = staff.find(employee => employee.employmentStatus === 'ACTIVE') ?? staff[0]
        if (defaultEmployee) setEmployeeId(String(defaultEmployee.id))
      })
      .catch(reason => setError(getErrorMessage(reason, 'Unable to load employees.')))
      .finally(() => setLoadingEmployees(false))
  }, [])

  const refresh = useCallback(async () => {
    if (!employeeId) return
    setLoadingCalendar(true)
    setError('')
    try {
      const [monthRecords, requests] = await Promise.all([
        getMonthlyAttendance(month.getFullYear(), month.getMonth() + 1, Number(employeeId)),
        getLeaveRequests(Number(employeeId)),
      ])
      setRecords(monthRecords)
      setLeaveRequests(requests)
    } catch (reason) {
      setError(getErrorMessage(reason, 'Unable to load this employee’s attendance.'))
    } finally {
      setLoadingCalendar(false)
    }
  }, [employeeId, month])

  useEffect(() => { void refresh() }, [refresh])

  const selectedEmployee = employees.find(employee => String(employee.id) === employeeId)
  const recordByDate = useMemo(() => new Map(records.map(record => [record.attendanceDate, record])), [records])
  const approvedLeaves = useMemo(() => leaveRequests.filter(request => request.status === 'APPROVED'), [leaveRequests])
  const cells = useMemo(() => monthCells(month), [month])
  const selectedRecord = recordByDate.get(selectedDate)
  const selectedLeaves = leaveRequests.filter(request => request.status === 'APPROVED' && isWithin(selectedDate, request.startDate, request.endDate))
  const selectedStatus = dayStatus(selectedDate, recordByDate, leaveRequests)
  const isSelectedToday = selectedDate === today()

  const summary = useMemo(() => {
    const monthStart = formatDate(month)
    const monthEnd = formatDate(new Date(month.getFullYear(), month.getMonth() + 1, 0))
    const currentMonth = month.getFullYear() === new Date().getFullYear() && month.getMonth() === new Date().getMonth()
    const cutoff = currentMonth ? today() : monthEnd
    const joiningDate = selectedEmployee?.dateOfJoining ?? monthStart
    const leaveDates = new Set<string>()

    for (const request of approvedLeaves) {
      const start = request.startDate > monthStart ? request.startDate : monthStart
      const endCandidate = request.endDate < cutoff ? request.endDate : cutoff
      if (start > endCandidate) continue
      for (let date = parseDate(start); formatDate(date) <= endCandidate; date.setDate(date.getDate() + 1)) {
        const value = formatDate(date)
        if (value >= joiningDate && !isWeekend(value)) leaveDates.add(value)
      }
    }

    let workingDays = 0
    const start = joiningDate > monthStart ? joiningDate : monthStart
    if (start <= cutoff) {
      for (let date = parseDate(start); formatDate(date) <= cutoff; date.setDate(date.getDate() + 1)) {
        if (!isWeekend(formatDate(date))) workingDays++
      }
    }

    const counts = { present: 0, absent: 0, halfDay: 0 }
    for (const record of records) {
      if (leaveDates.has(record.attendanceDate)) continue
      if (record.status === 'PRESENT') counts.present++
      if (record.status === 'ABSENT') counts.absent++
      if (record.status === 'HALF_DAY') counts.halfDay++
    }
    const chargeableDays = Math.max(0, workingDays - leaveDates.size)
    const percentage = chargeableDays === 0 ? 0 : Math.min(100, ((counts.present + counts.halfDay * 0.5) / chargeableDays) * 100)
    return { ...counts, leave: leaveDates.size, workingDays, percentage }
  }, [approvedLeaves, month, records, selectedEmployee])

  const changeMonth = (amount: number) => {
    const next = shiftMonth(month, amount)
    setMonth(next)
    setSelectedDate(formatDate(next))
  }

  const performCheck = async (action: 'in' | 'out') => {
    if (!selectedEmployee) return
    setBusy(true)
    try {
      if (action === 'in') await checkIn(selectedEmployee.id)
      else await checkOut(selectedEmployee.id)
      setToast({ message: action === 'in' ? 'Checked in successfully.' : 'Checked out successfully.', type: 'success' })
      await refresh()
    } catch (reason) {
      setToast({ message: getErrorMessage(reason, 'Attendance update failed.'), type: 'error' })
    } finally {
      setBusy(false)
    }
  }

  const updateStatus = async (status: AttendanceStatus) => {
    if (!selectedEmployee) return
    setBusy(true)
    try {
      await recordAttendance(selectedEmployee.id, selectedDate, status)
      setToast({ message: 'Attendance status updated.', type: 'success' })
      await refresh()
    } catch (reason) {
      setToast({ message: getErrorMessage(reason, 'Could not update attendance status.'), type: 'error' })
    } finally {
      setBusy(false)
    }
  }

  const monthLabel = month.toLocaleDateString(undefined, { month: 'long', year: 'numeric' })
  const canCheckIn = selectedEmployee?.employmentStatus === 'ACTIVE' && isSelectedToday && !selectedRecord?.checkIn
  const canCheckOut = selectedEmployee?.employmentStatus === 'ACTIVE' && isSelectedToday && Boolean(selectedRecord?.checkIn) && !selectedRecord?.checkOut

  return <PageFrame
    eyebrow="TIME & ATTENDANCE"
    title="Attendance"
    description="Review a team member’s monthly attendance and daily work details."
    action={<label className="attendance-employee-picker">Employee<select value={employeeId} disabled={loadingEmployees || employees.length === 0} onChange={event => setEmployeeId(event.target.value)}><option value="">Select employee</option>{employees.map(employee => <option key={employee.id} value={employee.id}>{employee.name}</option>)}</select></label>}
  >
    {error && <div className="state-panel error-panel"><p>{error}</p><button className="button button-secondary" onClick={() => void refresh()}>Try again</button></div>}

    <section className="attendance-summary" aria-label="Monthly attendance summary">
      <SummaryCard label="Present days" value={summary.present} tone="present" />
      <SummaryCard label="Absent days" value={summary.absent} tone="absent" />
      <SummaryCard label="Half days" value={summary.halfDay} tone="half-day" />
      <SummaryCard label="Leave days" value={summary.leave} tone="leave" />
      <SummaryCard label="Working days" value={summary.workingDays} tone="working" />
      <SummaryCard label="Attendance" value={`${summary.percentage.toFixed(0)}%`} tone="percentage" />
    </section>

    {loadingCalendar || loadingEmployees ? <section className="table-card"><div className="state-panel"><div className="spinner"/><p>Loading attendance calendar…</p></div></section> : employees.length === 0 ? <section className="table-card"><div className="state-panel empty-state"><h3>No employees found</h3><p>Add an employee before reviewing attendance.</p></div></section> : <div className="attendance-calendar-layout">
      <section className="attendance-calendar-card" aria-label={`${monthLabel} attendance calendar`}>
        <header className="attendance-calendar-header">
          <div><h2>{monthLabel}</h2><p>{selectedEmployee?.name ?? 'Select an employee'}</p></div>
          <div className="calendar-navigation">
            <button type="button" aria-label="Previous month" onClick={() => changeMonth(-1)}>‹</button>
            <button type="button" aria-label="Next month" onClick={() => changeMonth(1)}>›</button>
          </div>
        </header>

        {loadingCalendar ? <div className="calendar-loading"><div className="spinner"/><span>Updating calendar…</span></div> : <>
          <div className="attendance-weekdays" aria-hidden="true">{['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'].map(day => <span key={day}>{day}</span>)}</div>
          <div className="attendance-calendar-grid">
            {cells.map((cell, index) => {
              if (!cell.date) return <div className="attendance-calendar-blank" key={`blank-${index}`} aria-hidden="true" />
              const status = dayStatus(cell.date, recordByDate, leaveRequests)
              const selected = cell.date === selectedDate
              return <button
                className={`attendance-calendar-day day-${status.toLowerCase().replace('_', '-')} ${selected ? 'day-selected' : ''} ${cell.date === today() ? 'day-today' : ''}`}
                type="button"
                key={cell.date}
                aria-label={`${monthLabel} ${cell.day}: ${statusText(status)}`}
                aria-pressed={selected}
                onClick={() => setSelectedDate(cell.date!)}
                title={`${statusText(status)}${recordByDate.get(cell.date)?.checkIn ? ` · ${recordByDate.get(cell.date)?.checkIn}` : ''}`}
              >
                <span className="calendar-day-number">{cell.day}</span>
                <span className="calendar-day-status"><b aria-hidden="true">{statusMark(status)}</b><span>{statusText(status)}</span></span>
              </button>
            })}
          </div>
        </>}

        <div className="attendance-legend" aria-label="Calendar legend">
          {(['PRESENT', 'ABSENT', 'HALF_DAY', 'LEAVE', 'WEEKEND', 'NO_RECORD'] as DayStatus[]).map(status => <span key={status} className={`legend-item legend-${status.toLowerCase().replace('_', '-')}`}><b aria-hidden="true">{statusMark(status)}</b>{statusText(status)}</span>)}
        </div>
      </section>

      <aside className="attendance-day-card">
        <div className="attendance-day-heading"><p className="eyebrow">DAY DETAILS</p><h2>{parseDate(selectedDate).toLocaleDateString(undefined, { weekday: 'long', month: 'long', day: 'numeric', year: 'numeric' })}</h2><span className={`attendance-detail-status detail-${selectedStatus.toLowerCase().replace('_', '-')}`}><b aria-hidden="true">{statusMark(selectedStatus)}</b>{statusText(selectedStatus)}</span></div>
        {selectedLeaves.length > 0 && <div className="attendance-leave-note"><strong>{selectedLeaves[0].leaveType}</strong><span>{selectedLeaves[0].reason}</span></div>}
        {selectedRecord ? <dl className="attendance-detail-list">
          <div><dt>Attendance status</dt><dd>{statusText(selectedRecord.status)}</dd></div>
          <div><dt>Check-in</dt><dd>{selectedRecord.checkIn ?? 'Not recorded'}</dd></div>
          <div><dt>Check-out</dt><dd>{selectedRecord.checkOut ?? 'Not recorded'}</dd></div>
          <div><dt>Working time</dt><dd>{duration(selectedRecord.checkIn, selectedRecord.checkOut) ?? (selectedRecord.checkIn ? 'In progress' : 'Not available')}</dd></div>
        </dl> : selectedLeaves.length === 0 ? <p className="attendance-no-record">{selectedStatus === 'WEEKEND' ? 'Weekend / non-working day. No attendance record.' : 'No attendance record for this date.'}</p> : <p className="attendance-no-record">Approved leave. No attendance record for this date.</p>}

        {user?.role !== 'EMPLOYEE' && selectedEmployee?.employmentStatus === 'ACTIVE' && !isWeekend(selectedDate) && selectedLeaves.length === 0 && <label className="attendance-status-control">Record status<select value={selectedRecord?.status ?? ''} disabled={busy} onChange={event => void updateStatus(event.target.value as AttendanceStatus)}><option value="" disabled>Select status</option><option value="PRESENT">Present</option><option value="ABSENT">Absent</option><option value="HALF_DAY">Half Day</option></select></label>}
        {(canCheckIn || canCheckOut) && <button type="button" className={`button ${canCheckOut ? 'button-primary' : 'button-secondary'} attendance-check-button`} disabled={busy} onClick={() => void performCheck(canCheckIn ? 'in' : 'out')}>{busy ? 'Working…' : canCheckIn ? 'Check in' : 'Check out'}</button>}
        {selectedEmployee?.employmentStatus === 'ACTIVE' && isSelectedToday && selectedRecord?.checkOut && <p className="attendance-complete-note">Today’s attendance is complete.</p>}
      </aside>
    </div>}
    {toast && <Toast {...toast} onClose={() => setToast(null)} />}
  </PageFrame>
}

function SummaryCard({ label, value, tone }: { label: string; value: string | number; tone: string }) {
  return <article className={`attendance-summary-card summary-${tone}`}><span className="summary-dot" aria-hidden="true"/><div><p>{label}</p><strong>{value}</strong></div></article>
}
