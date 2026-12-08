import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { getEmployees } from "../services/employees";
import {
  checkIn,
  checkOut,
  getMonthlyAttendance,
  recordAttendance,
} from "../services/attendance";
import { getLeaveRequests } from "../services/leaves";
import type { Employee } from "../types/employee";
import type {
  Attendance,
  AttendanceStatus,
  LeaveRequest,
} from "../types/modules";
import { getErrorMessage } from "../utils/errors";
import { PageFrame } from "./PageFrame";
import { Toast } from "../components/Toast";
import { useAuth } from "../contexts/AuthContext";
import { Pagination } from "../components/Pagination";
import { DEFAULT_PAGE_SIZE, getPageSlice } from "../utils/pagination";

type DayStatus = AttendanceStatus | "LEAVE" | "WEEKEND" | "NO_RECORD";
type CalendarCell = { date: string | null; day: number | null };

const today = () => formatDate(new Date());

function formatDate(date: Date) {
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}-${String(date.getDate()).padStart(2, "0")}`;
}

function parseDate(value: string) {
  const [year, month, day] = value.split("-").map(Number);
  return new Date(year, month - 1, day);
}

function shiftMonth(date: Date, amount: number) {
  return new Date(date.getFullYear(), date.getMonth() + amount, 1);
}

function monthCells(month: Date): CalendarCell[] {
  const count = new Date(
    month.getFullYear(),
    month.getMonth() + 1,
    0,
  ).getDate();
  const leading =
    (new Date(month.getFullYear(), month.getMonth(), 1).getDay() + 6) % 7;
  const total = Math.ceil((leading + count) / 7) * 7;
  return Array.from({ length: total }, (_, index) => {
    const day = index - leading + 1;
    return day < 1 || day > count
      ? { date: null, day: null }
      : {
          date: formatDate(
            new Date(month.getFullYear(), month.getMonth(), day),
          ),
          day,
        };
  });
}

function isWeekend(date: string) {
  const day = parseDate(date).getDay();
  return day === 0 || day === 6;
}

function isWithin(value: string, start: string, end: string) {
  return value >= start && value <= end;
}

function dayStatus(
  date: string,
  records: Map<string, Attendance>,
  leaveRequests: LeaveRequest[],
): DayStatus {
  const record = records.get(date);
  if (record) return record.status;
  if (
    leaveRequests.some(
      (request) =>
        request.status === "APPROVED" &&
        isWithin(date, request.startDate, request.endDate),
    )
  )
    return "LEAVE";
  return isWeekend(date) ? "WEEKEND" : "NO_RECORD";
}

function statusText(status: DayStatus) {
  switch (status) {
    case "PRESENT":
      return "Present";
    case "ABSENT":
      return "Absent";
    case "HALF_DAY":
      return "Half Day";
    case "LEAVE":
      return "Leave";
    case "WEEKEND":
      return "Weekend";
    case "NO_RECORD":
      return "No record";
  }
}

function statusMark(status: DayStatus) {
  switch (status) {
    case "PRESENT":
      return "✓";
    case "ABSENT":
      return "×";
    case "HALF_DAY":
      return "½";
    case "LEAVE":
      return "L";
    case "WEEKEND":
      return "—";
    case "NO_RECORD":
      return "·";
  }
}

export function AttendancePage() {
  const { user } = useAuth();
  const [employees, setEmployees] = useState<Employee[]>([]);
  const [employeeId, setEmployeeId] = useState(() =>
    user?.role === "EMPLOYEE" ? String(user.employeeId ?? "") : "all",
  );
  const [month, setMonth] = useState(() => {
    const date = new Date();
    return new Date(date.getFullYear(), date.getMonth(), 1);
  });
  const [yearDraft, setYearDraft] = useState(() => String(new Date().getFullYear()));
  const [selectedDate, setSelectedDate] = useState(today);
  const [recordStatus, setRecordStatus] = useState<"ALL" | AttendanceStatus>(
    "ALL",
  );
  const [records, setRecords] = useState<Attendance[]>([]);
  const [leaveRequests, setLeaveRequests] = useState<LeaveRequest[]>([]);
  const [loadingEmployees, setLoadingEmployees] = useState(true);
  const [loadingCalendar, setLoadingCalendar] = useState(true);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const actionLocked = useRef(false);
  const refreshSequence = useRef(0);
  const [toast, setToast] = useState<{
    message: string;
    type: "success" | "error";
  } | null>(null);

  useEffect(() => {
    getEmployees()
      .then((staff) => {
        setEmployees(staff);
        if (user?.role === "EMPLOYEE") {
          const ownEmployee = staff.find(
            (employee) => employee.id === user.employeeId,
          );
          if (ownEmployee) setEmployeeId(String(ownEmployee.id));
        } else setEmployeeId("all");
      })
      .catch((reason) =>
        setError(getErrorMessage(reason, "Unable to load employees.")),
      )
      .finally(() => setLoadingEmployees(false));
  }, [user?.employeeId, user?.role]);

  const refresh = useCallback(async () => {
    const sequence = ++refreshSequence.current;
    setLoadingCalendar(true);
    setError("");
    try {
      const selectedEmployeeId =
        employeeId && employeeId !== "all" ? Number(employeeId) : undefined;
      const [monthRecords, requests] = await Promise.all([
        getMonthlyAttendance(
          month.getFullYear(),
          month.getMonth() + 1,
          selectedEmployeeId,
        ),
        getLeaveRequests(selectedEmployeeId),
      ]);
      if (sequence === refreshSequence.current) {
        setRecords(monthRecords);
        setLeaveRequests(requests);
      }
    } catch (reason) {
      if (sequence === refreshSequence.current) {
        setRecords([]);
        setLeaveRequests([]);
        setError(
          getErrorMessage(reason, "Unable to load attendance for this view."),
        );
      }
    } finally {
      if (sequence === refreshSequence.current) setLoadingCalendar(false);
    }
  }, [employeeId, month]);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const selectedEmployee = employees.find(
    (employee) => String(employee.id) === employeeId,
  );
  const allScope = employeeId === "all" && user?.role !== "EMPLOYEE";
  const recordByDate = useMemo(
    () => new Map(records.map((record) => [record.attendanceDate, record])),
    [records],
  );
  const cells = useMemo(() => monthCells(month), [month]);
  const selectedRecord = recordByDate.get(selectedDate);
  const selectedLeaves = leaveRequests.filter(
    (request) =>
      request.status === "APPROVED" &&
      isWithin(selectedDate, request.startDate, request.endDate),
  );
  const selectedStatus = dayStatus(selectedDate, recordByDate, leaveRequests);
  const isSelectedToday = selectedDate === today();

  const summary = useMemo(
    () =>
      records.reduce(
        (counts, record) => {
          if (record.status === "PRESENT") counts.present++;
          if (record.status === "ABSENT") counts.absent++;
          if (record.status === "HALF_DAY") counts.halfDay++;
          return counts;
        },
        { present: 0, absent: 0, halfDay: 0 },
      ),
    [records],
  );
  const visibleRecords = useMemo(
    () =>
      recordStatus === "ALL"
        ? records
        : records.filter((record) => record.status === recordStatus),
    [records, recordStatus],
  );

  const changeMonth = (amount: number) => {
    const next = shiftMonth(month, amount);
    setMonth(next);
    setSelectedDate(formatDate(next));
  };

  useEffect(() => setYearDraft(String(month.getFullYear())), [month]);
  const applyYear = () => {
    const year = Number(yearDraft);
    if (!Number.isInteger(year) || year < 1000 || year > 9999) {
      setYearDraft(String(month.getFullYear()));
      return;
    }
    const next = new Date(year, month.getMonth(), 1);
    setMonth(next);
    setSelectedDate(formatDate(next));
  };

  const performCheck = async (action: "in" | "out") => {
    if (!selectedEmployee || actionLocked.current) return;
    actionLocked.current = true;
    setBusy(true);
    try {
      if (action === "in") await checkIn(selectedEmployee.id);
      else await checkOut(selectedEmployee.id);
      setToast({
        message:
          action === "in"
            ? "Checked in successfully."
            : "Checked out successfully.",
        type: "success",
      });
      await refresh();
    } catch (reason) {
      setToast({
        message: getErrorMessage(reason, "Attendance update failed."),
        type: "error",
      });
    } finally {
      actionLocked.current = false;
      setBusy(false);
    }
  };

  const updateStatus = async (status: AttendanceStatus) => {
    if (!selectedEmployee || actionLocked.current) return;
    actionLocked.current = true;
    setBusy(true);
    try {
      await recordAttendance(selectedEmployee.id, selectedDate, status);
      setToast({ message: "Attendance status updated.", type: "success" });
      await refresh();
    } catch (reason) {
      setToast({
        message: getErrorMessage(reason, "Could not update attendance status."),
        type: "error",
      });
    } finally {
      actionLocked.current = false;
      setBusy(false);
    }
  };

  const monthLabel = month.toLocaleDateString(undefined, {
    month: "long",
    year: "numeric",
  });
  const isCurrentMonth =
    month.getFullYear() === new Date().getFullYear() &&
    month.getMonth() === new Date().getMonth();
  const pageDescription =
    user?.role === "EMPLOYEE"
      ? "Review your attendance calendar and recorded work times."
      : user?.role === "MANAGER"
        ? "Review attendance for employees in your reporting team."
        : "Review attendance across the organization.";
  const canCheckIn =
    selectedEmployee?.employmentStatus === "ACTIVE" &&
    isSelectedToday &&
    !selectedRecord?.checkIn;
  const canCheckOut =
    selectedEmployee?.employmentStatus === "ACTIVE" &&
    isSelectedToday &&
    Boolean(selectedRecord?.checkIn) &&
    !selectedRecord?.checkOut;

  return (
    <PageFrame
      eyebrow="TIME & ATTENDANCE"
      title="Attendance"
      description={pageDescription}
      action={
        <label className="attendance-employee-picker">
          {user?.role === "MANAGER" ? "Team member" : "Employee"}
          <select
            value={employeeId}
            disabled={loadingEmployees || employees.length === 0}
            onChange={(event) => setEmployeeId(event.target.value)}
          >
            {user?.role !== "EMPLOYEE" && (
              <option value="all">
                {user?.role === "MANAGER" ? "Entire team" : "All employees"}
              </option>
            )}
            {employees.map((employee) => (
              <option key={employee.id} value={employee.id}>
                {employee.name}
              </option>
            ))}
          </select>
        </label>
      }
    >
      {error && (
        <div className="state-panel error-panel">
          <p>{error}</p>
          <button
            className="button button-secondary"
            onClick={() => void refresh()}
          >
            Try again
          </button>
        </div>
      )}

      <section
        className="attendance-summary"
        aria-label="Monthly recorded attendance summary"
        aria-busy={loadingCalendar}
      >
        <SummaryCard
          label={allScope ? "Present entries" : "Present days"}
          value={summary.present}
          tone="present"
        />
        <SummaryCard
          label={allScope ? "Absent entries" : "Absent days"}
          value={summary.absent}
          tone="absent"
        />
        <SummaryCard
          label={allScope ? "Half-day entries" : "Half days"}
          value={summary.halfDay}
          tone="half-day"
        />
        <SummaryCard
          label={allScope ? "Total scoped records" : "Recorded entries"}
          value={summary.present + summary.absent + summary.halfDay}
          tone="working"
        />
      </section>

      {loadingCalendar || loadingEmployees ? (
        <section className="table-card">
          <div className="state-panel">
            <div className="spinner" />
            <p>Loading attendance calendar…</p>
          </div>
        </section>
      ) : employees.length === 0 ? (
        <section className="table-card">
          <div className="state-panel empty-state">
            <h3>No authorized employee records</h3>
            <p>
              There are no attendance records available in your account scope.
            </p>
          </div>
        </section>
      ) : allScope ? (
        <AttendanceScopeHeader
          monthLabel={monthLabel}
          year={month.getFullYear()}
          yearDraft={yearDraft}
          onYearDraftChange={setYearDraft}
          onYearCommit={applyYear}
          isCurrentMonth={isCurrentMonth}
          onPrevious={() => changeMonth(-1)}
          onNext={() => changeMonth(1)}
          onToday={() => {
            const current = new Date();
            setMonth(new Date(current.getFullYear(), current.getMonth(), 1));
            setSelectedDate(today());
          }}
          description={
            user?.role === "MANAGER"
              ? "Attendance records for your authorized reporting team."
              : "Attendance records across the organization."
          }
        />
      ) : (
        <div className="attendance-calendar-layout">
          <section
            className="attendance-calendar-card"
            aria-label={`${monthLabel} attendance calendar`}
          >
            <header className="attendance-calendar-header">
              <div>
                <h2>{monthLabel}</h2>
                <p>{selectedEmployee?.name ?? "Select an employee"}</p>
              </div>
              <div className="calendar-navigation">
                <label className="attendance-year-control">
                  <span className="sr-only">Attendance year</span>
                  <input
                    aria-label="Attendance year"
                    type="number"
                    min={1000}
                    max={9999}
                    value={yearDraft}
                    onChange={(event) => setYearDraft(event.target.value)}
                    onBlur={applyYear}
                    onKeyDown={(event) => { if (event.key === "Enter") applyYear(); }}
                  />
                </label>
                <button
                  type="button"
                  aria-label="Previous month"
                  title="Previous month"
                  onClick={() => changeMonth(-1)}
                >
                  ‹
                </button>
                {!isCurrentMonth && (
                  <button
                    type="button"
                    className="calendar-today-button"
                    onClick={() => {
                      const current = new Date();
                      setMonth(
                        new Date(current.getFullYear(), current.getMonth(), 1),
                      );
                      setSelectedDate(today());
                    }}
                  >
                    Today
                  </button>
                )}
                <button
                  type="button"
                  aria-label="Next month"
                  title="Next month"
                  onClick={() => changeMonth(1)}
                >
                  ›
                </button>
              </div>
            </header>

            {loadingCalendar ? (
              <div className="calendar-loading">
                <div className="spinner" />
                <span>Updating calendar…</span>
              </div>
            ) : (
              <>
                <div className="attendance-weekdays" aria-hidden="true">
                  {["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"].map(
                    (day) => (
                      <span key={day}>{day}</span>
                    ),
                  )}
                </div>
                <div className="attendance-calendar-grid">
                  {cells.map((cell, index) => {
                    if (!cell.date)
                      return (
                        <div
                          className="attendance-calendar-blank"
                          key={`blank-${index}`}
                          aria-hidden="true"
                        />
                      );
                    const status = dayStatus(
                      cell.date,
                      recordByDate,
                      leaveRequests,
                    );
                    const selected = cell.date === selectedDate;
                    return (
                      <button
                        className={`attendance-calendar-day day-${status.toLowerCase().replace("_", "-")} ${selected ? "day-selected" : ""} ${cell.date === today() ? "day-today" : ""}`}
                        type="button"
                        key={cell.date}
                        aria-label={`${monthLabel} ${cell.day}: ${statusText(status)}`}
                        aria-pressed={selected}
                        onClick={() => setSelectedDate(cell.date!)}
                        title={`${statusText(status)}${recordByDate.get(cell.date)?.checkIn ? ` · ${recordByDate.get(cell.date)?.checkIn}` : ""}`}
                      >
                        <span className="calendar-day-number">{cell.day}</span>
                        <span className="calendar-day-status">
                          <b aria-hidden="true">{statusMark(status)}</b>
                          <span>{statusText(status)}</span>
                        </span>
                      </button>
                    );
                  })}
                </div>
              </>
            )}

            <div
              className="attendance-legend"
              aria-label="Attendance statuses and calendar context"
            >
              <div className="attendance-legend-group">
                <strong>Recorded status</strong>
                {(["PRESENT", "ABSENT", "HALF_DAY"] as DayStatus[]).map(
                  (status) => (
                    <span
                      key={status}
                      className={`legend-item legend-${status.toLowerCase().replace("_", "-")}`}
                    >
                      <b aria-hidden="true">{statusMark(status)}</b>
                      {statusText(status)}
                    </span>
                  ),
                )}
              </div>
              <div className="attendance-legend-group">
                <strong>Calendar context</strong>
                {(["LEAVE", "WEEKEND", "NO_RECORD"] as DayStatus[]).map(
                  (status) => (
                    <span
                      key={status}
                      className={`legend-item legend-${status.toLowerCase().replace("_", "-")}`}
                    >
                      <b aria-hidden="true">{statusMark(status)}</b>
                      {statusText(status)}
                    </span>
                  ),
                )}
              </div>
            </div>
          </section>

          <aside className="attendance-day-card">
            <div className="attendance-day-heading">
              <p className="eyebrow">DAY DETAILS</p>
              <h2>
                {parseDate(selectedDate).toLocaleDateString(undefined, {
                  weekday: "long",
                  month: "long",
                  day: "numeric",
                  year: "numeric",
                })}
              </h2>
              <span
                className={`attendance-detail-status detail-${selectedStatus.toLowerCase().replace("_", "-")}`}
              >
                <b aria-hidden="true">{statusMark(selectedStatus)}</b>
                {statusText(selectedStatus)}
              </span>
            </div>
            {selectedLeaves.length > 0 && (
              <div className="attendance-leave-note">
                <strong>{selectedLeaves[0].leaveType}</strong>
                <span>{selectedLeaves[0].reason}</span>
              </div>
            )}
            {selectedRecord ? (
              <dl className="attendance-detail-list">
                <div>
                  <dt>Attendance status</dt>
                  <dd>{statusText(selectedRecord.status)}</dd>
                </div>
                <div>
                  <dt>Check-in</dt>
                  <dd>{selectedRecord.checkIn ?? "Not recorded"}</dd>
                </div>
                <div>
                  <dt>Check-out</dt>
                  <dd>{selectedRecord.checkOut ?? "Not recorded"}</dd>
                </div>
              </dl>
            ) : selectedLeaves.length === 0 ? (
              <p className="attendance-no-record">
                {selectedStatus === "WEEKEND"
                  ? "Weekend / non-working day. No attendance record."
                  : "No attendance record for this date."}
              </p>
            ) : (
              <p className="attendance-no-record">
                Approved leave. No attendance record for this date.
              </p>
            )}

            {user?.role !== "EMPLOYEE" &&
              selectedEmployee?.employmentStatus === "ACTIVE" &&
              !isWeekend(selectedDate) &&
              selectedLeaves.length === 0 && (
                <label className="attendance-status-control">
                  Record status
                  <select
                    value={selectedRecord?.status ?? ""}
                    disabled={busy}
                    onChange={(event) =>
                      void updateStatus(event.target.value as AttendanceStatus)
                    }
                  >
                    <option value="" disabled>
                      Select status
                    </option>
                    <option value="PRESENT">Present</option>
                    <option value="ABSENT">Absent</option>
                    <option value="HALF_DAY">Half Day</option>
                  </select>
                </label>
              )}
            {(canCheckIn || canCheckOut) && (
              <button
                type="button"
                className={`button ${canCheckOut ? "button-primary" : "button-secondary"} attendance-check-button`}
                disabled={busy}
                onClick={() => void performCheck(canCheckIn ? "in" : "out")}
              >
                {busy ? "Working…" : canCheckIn ? "Check in" : "Check out"}
              </button>
            )}
            {selectedEmployee?.employmentStatus === "ACTIVE" &&
              isSelectedToday &&
              selectedRecord?.checkOut && (
                <p className="attendance-complete-note">
                  Today’s attendance is complete.
                </p>
              )}
          </aside>
        </div>
      )}
      {!loadingCalendar && !error && employees.length > 0 && (
        <AttendanceRecords
          records={visibleRecords}
          status={recordStatus}
          onStatusChange={setRecordStatus}
          monthLabel={monthLabel}
          onSelectDate={allScope ? undefined : setSelectedDate}
          showEmployee={allScope}
        />
      )}
      {toast && <Toast {...toast} onClose={() => setToast(null)} />}
    </PageFrame>
  );
}

function AttendanceScopeHeader({
  monthLabel,
  year,
  yearDraft,
  onYearDraftChange,
  onYearCommit,
  isCurrentMonth,
  onPrevious,
  onNext,
  onToday,
  description,
}: {
  monthLabel: string;
  year: number;
  yearDraft: string;
  onYearDraftChange: (year: string) => void;
  onYearCommit: () => void;
  isCurrentMonth: boolean;
  onPrevious: () => void;
  onNext: () => void;
  onToday: () => void;
  description: string;
}) {
  return (
    <section className="table-card attendance-scope-header">
      <div>
        <p className="eyebrow">MONTHLY SCOPE</p>
        <h2>{monthLabel}</h2>
        <p>{description}</p>
      </div>
      <div className="calendar-navigation">
        <label className="attendance-year-control">
          <span className="sr-only">Attendance year</span>
          <input
            aria-label="Attendance year"
            type="number"
            min={1000}
            max={9999}
            value={yearDraft}
            placeholder={String(year)}
            onChange={(event) => onYearDraftChange(event.target.value)}
            onBlur={onYearCommit}
            onKeyDown={(event) => { if (event.key === "Enter") onYearCommit(); }}
          />
        </label>
        <button type="button" aria-label="Previous month" onClick={onPrevious}>
          ‹
        </button>
        {!isCurrentMonth && (
          <button
            type="button"
            className="calendar-today-button"
            onClick={onToday}
          >
            Today
          </button>
        )}
        <button type="button" aria-label="Next month" onClick={onNext}>
          ›
        </button>
      </div>
    </section>
  );
}

function AttendanceRecords({
  records,
  status,
  onStatusChange,
  monthLabel,
  onSelectDate,
  showEmployee,
}: {
  records: Attendance[];
  status: "ALL" | AttendanceStatus;
  onStatusChange: (value: "ALL" | AttendanceStatus) => void;
  monthLabel: string;
  onSelectDate?: (value: string) => void;
  showEmployee: boolean;
}) {
  const [page, setPage] = useState(1);
  const pageSlice = getPageSlice(records, page, DEFAULT_PAGE_SIZE);
  useEffect(() => setPage(1), [records, status]);
  return (
    <section className="table-card attendance-records-card">
      <div className="table-card-header attendance-records-header">
        <div>
          <h2>Attendance records</h2>
          <p>
            {monthLabel} · {records.length} record
            {records.length === 1 ? "" : "s"}
          </p>
        </div>
        <label className="attendance-record-filter">
          Status
          <select
            value={status}
            onChange={(event) =>
              onStatusChange(event.target.value as "ALL" | AttendanceStatus)
            }
          >
            <option value="ALL">All statuses</option>
            <option value="PRESENT">Present</option>
            <option value="ABSENT">Absent</option>
            <option value="HALF_DAY">Half day</option>
          </select>
        </label>
      </div>
      {records.length === 0 ? (
        <div className="state-panel empty-state">
          <h3>
            No attendance records
            {status === "ALL"
              ? " this month"
              : ` with status ${statusText(status)}`}
          </h3>
          <p>Attendance records from the selected month will appear here.</p>
        </div>
      ) : (
        <div className="table-scroll attendance-record-table-scroll">
          <table
            className={`attendance-record-table ${showEmployee ? "attendance-org-record-table" : ""}`}
          >
            <thead>
              <tr>
                {showEmployee && <th>EMPLOYEE</th>}
                <th>DATE</th>
                <th>STATUS</th>
                <th>CHECK-IN</th>
                <th>CHECK-OUT</th>
              </tr>
            </thead>
            <tbody>
              {pageSlice.items.map((record) => (
                <tr key={record.id}>
                  {showEmployee && (
                    <td data-label="Employee">{record.employeeName}</td>
                  )}
                  <td data-label="Date">
                    {onSelectDate ? (
                      <button
                        className="attendance-record-date"
                        type="button"
                        onClick={() => onSelectDate(record.attendanceDate)}
                      >
                        {parseDate(record.attendanceDate).toLocaleDateString(
                          undefined,
                          {
                            weekday: "short",
                            month: "short",
                            day: "numeric",
                            year: "numeric",
                          },
                        )}
                      </button>
                    ) : (
                      <time dateTime={record.attendanceDate}>
                        {parseDate(record.attendanceDate).toLocaleDateString(
                          undefined,
                          {
                            weekday: "short",
                            month: "short",
                            day: "numeric",
                            year: "numeric",
                          },
                        )}
                      </time>
                    )}
                  </td>
                  <td data-label="Status">
                    <span
                      className={`status-pill status-${record.status.toLowerCase()}`}
                    >
                      {statusText(record.status)}
                    </span>
                  </td>
                  <td data-label="Check-in">{record.checkIn ?? "—"}</td>
                  <td data-label="Check-out">{record.checkOut ?? "—"}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {records.length > 0 && (
        <Pagination {...pageSlice} totalItems={records.length} itemLabel="attendance records" onPageChange={setPage} />
      )}
    </section>
  );
}

function SummaryCard({
  label,
  value,
  tone,
}: {
  label: string;
  value: string | number;
  tone: string;
}) {
  return (
    <article className={`attendance-summary-card summary-${tone}`}>
      <span className="summary-dot" aria-hidden="true" />
      <div>
        <p>{label}</p>
        <strong>{value}</strong>
      </div>
    </article>
  );
}
