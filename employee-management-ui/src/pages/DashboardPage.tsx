import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { Icon } from "../components/Icon";
import { toast } from "../components/Toast";
import { VerificationBadge } from "../components/VerificationBadge";
import { useAuth } from "../contexts/AuthContext";
import { getMonthlyAttendance } from "../services/attendance";
import {
  getDashboardSummary,
  getPersonalDashboard,
} from "../services/dashboard";
import { getLeaveRequests } from "../services/leaves";
import { getErrorMessage } from "../utils/errors";
import type {
  Attendance,
  DashboardSummary,
  LeaveRequest,
  PersonalDashboard,
} from "../types/modules";
import { PageFrame } from "./PageFrame";

export function DashboardPage() {
  const { user } = useAuth();
  const [organization, setOrganization] = useState<DashboardSummary | null>(
    null,
  );
  const [personal, setPersonal] = useState<PersonalDashboard | null>(null);
  const [attendance, setAttendance] = useState<Attendance[]>([]);
  const [leaveRequests, setLeaveRequests] = useState<LeaveRequest[]>([]);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);

  const refresh = useCallback(async () => {
    setLoading(true);
    setError("");
    setOrganization(null);
    setPersonal(null);
    setAttendance([]);
    setLeaveRequests([]);
    try {
      if (user?.role === "ADMIN" || user?.role === "HR") {
        setOrganization(await getDashboardSummary());
      } else {
        const summary = await getPersonalDashboard();
        if (summary.role === "EMPLOYEE") {
          const now = new Date();
          const [monthlyAttendance, requests] = await Promise.all([
            getMonthlyAttendance(
              now.getFullYear(),
              now.getMonth() + 1,
              summary.employeeId,
            ),
            getLeaveRequests(summary.employeeId),
          ]);
          setAttendance(monthlyAttendance);
          setLeaveRequests(requests);
        }
        setPersonal(summary);
      }
    } catch (reason) {
      const message = getErrorMessage(
        reason,
        "Dashboard data could not be loaded. Check your connection and try again.",
      );
      setError(message);
      toast.error(message);
    } finally {
      setLoading(false);
    }
  }, [user?.id, user?.employeeId, user?.role]);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  if (loading)
    return (
      <PageFrame title="Dashboard">
        <div className="state-panel" role="status">
          <div className="spinner" />
          <p>Loading dashboard…</p>
        </div>
      </PageFrame>
    );
  if (error)
    return (
      <PageFrame title="Dashboard">
        <div className="state-panel error-panel" role="alert">
          <p>Dashboard data could not be loaded.</p>
          <button
            className="button button-secondary"
            onClick={() => void refresh()}
          >
            Try again
          </button>
        </div>
      </PageFrame>
    );
  if (user?.role === "ADMIN" || user?.role === "HR") {
    return organization ? (
      <OrganizationDashboard data={organization} />
    ) : (
      <DashboardEmpty message="No organization dashboard data is available." />
    );
  }
  if (!personal)
    return (
      <DashboardEmpty message="No dashboard data is available for this account." />
    );
  if (personal.role === "MANAGER") return <ManagerDashboard data={personal} />;
  return (
    <EmployeeDashboard
      data={personal}
      attendance={attendance}
      leaveRequests={leaveRequests}
      emailVerified={Boolean(user?.emailVerified)}
      mobileVerified={Boolean(user?.mobileVerified)}
    />
  );
}

function MetricCard({
  label,
  value,
  icon,
  detail,
}: {
  label: string;
  value: string | number;
  icon: "users" | "building" | "clock" | "plane" | "check" | "pause";
  detail?: string;
}) {
  return (
    <article className="stat-card">
      <span className="stat-icon">
        <Icon name={icon} />
      </span>
      <div>
        <p>{label}</p>
        <strong>{value}</strong>
        {detail && <small className="dashboard-metric-detail">{detail}</small>}
      </div>
    </article>
  );
}

function OrganizationDashboard({ data }: { data: DashboardSummary }) {
  const maxJoin = Math.max(
    1,
    ...data.joiningStatistics.map((item) => item.employeeCount),
  );
  return (
    <PageFrame
      eyebrow="ORGANIZATION"
      title="Dashboard"
      description="A current overview of your people, attendance and leave requests."
    >
      <div className="stat-grid organization-stat-grid">
        <MetricCard
          label="Total employees"
          value={data.totalEmployees}
          icon="users"
          detail={`${data.activeEmployees} active · ${data.inactiveEmployees} inactive`}
        />
        <MetricCard
          label="Departments"
          value={data.totalDepartments}
          icon="building"
          detail="Across the organization"
        />
        <MetricCard
          label="Attendance today"
          value={data.presentToday}
          icon="clock"
          detail={`${data.absentToday} absent · ${data.halfDayToday} half day`}
        />
        <MetricCard
          label="Pending leave"
          value={data.pendingLeaveRequests}
          icon="plane"
          detail="Requests awaiting a decision"
        />
      </div>
      <div className="dashboard-grid">
        <section className="table-card">
          <div className="table-card-header">
            <div>
              <h2>Department distribution</h2>
              <p>Employees by department</p>
            </div>
            <Link className="text-link" to="/departments">
              View departments
            </Link>
          </div>
          {data.departmentDistribution.length === 0 ? (
            <div className="state-panel empty-state">
              <h3>No departments yet</h3>
              <p>
                Department distribution will appear here when departments are
                added.
              </p>
            </div>
          ) : (
            <div className="distribution-list">
              {data.departmentDistribution.map((row) => (
                <div className="distribution-row" key={row.department}>
                  <span>{row.department}</span>
                  <div className="distribution-track">
                    <i
                      style={{
                        width: `${data.totalEmployees ? Math.min(100, (row.employeeCount / data.totalEmployees) * 100) : 0}%`,
                      }}
                    />
                  </div>
                  <strong>{row.employeeCount}</strong>
                </div>
              ))}
            </div>
          )}
        </section>
        <section className="table-card">
          <div className="table-card-header">
            <div>
              <h2>Recent hires</h2>
              <p>Latest joining records</p>
            </div>
            <Link className="text-link" to="/employees">
              View employees
            </Link>
          </div>
          {data.recentEmployees.length === 0 ? (
            <div className="state-panel empty-state">
              <h3>No recent hires</h3>
              <p>New employee records will appear here.</p>
            </div>
          ) : (
            <div className="recent-list">
              {data.recentEmployees.map((employee) => (
                <Link
                  to={`/employees/${employee.id}`}
                  className="recent-row"
                  key={employee.id}
                >
                  <span className="avatar employee-avatar">
                    {employee.name
                      .split(/\s+/)
                      .slice(0, 2)
                      .map((part) => part[0])
                      .join("")
                      .toUpperCase()}
                  </span>
                  <span>
                    <strong>{employee.name}</strong>
                    <small>{employee.designation || employee.department}</small>
                  </span>
                  <time>{formatDate(employee.dateOfJoining)}</time>
                </Link>
              ))}
            </div>
          )}
        </section>
        {data.joiningStatistics.length > 0 && (
          <section className="table-card joining-card">
            <div className="table-card-header">
              <div>
                <h2>New joiners</h2>
                <p>Monthly employee starts</p>
              </div>
            </div>
            <div className="join-bars">
              {data.joiningStatistics.map((item) => (
                <div className="join-bar-item" key={item.month}>
                  <strong>{item.employeeCount}</strong>
                  <div className="join-bar-track">
                    <i
                      style={{
                        height: `${Math.max(item.employeeCount ? 8 : 2, (item.employeeCount / maxJoin) * 100)}%`,
                      }}
                    />
                  </div>
                  <span>{formatMonth(item.month)}</span>
                </div>
              ))}
            </div>
          </section>
        )}
      </div>
    </PageFrame>
  );
}

function ManagerDashboard({ data }: { data: PersonalDashboard }) {
  const approvalCount = data.pendingApprovals.length;
  return (
    <PageFrame
      eyebrow="TEAM OVERVIEW"
      title="Dashboard"
      description={`Team status for ${data.employeeName}.`}
    >
      <div className="stat-grid manager-stat-grid">
        <MetricCard
          label="Team members"
          value={data.teamMembers}
          icon="users"
          detail="Direct and indirect reports"
        />
        <MetricCard
          label="Team attendance"
          value={`${data.attendancePercent.toFixed(0)}%`}
          icon="clock"
          detail={`Team incl. you: ${data.presentDays} present · ${data.absentDays} absent · ${data.halfDays} half days`}
        />
        <MetricCard
          label="Pending approvals"
          value={approvalCount}
          icon="plane"
          detail="Assigned to you"
        />
      </div>
      <div className="dashboard-grid manager-dashboard-grid">
        <section className="table-card">
          <div className="table-card-header">
            <div>
              <h2>Team leave overview</h2>
              <p>Current month</p>
            </div>
            <Link className="text-link" to="/leave">
              Open leave management
            </Link>
          </div>
          <div className="team-leave-overview">
            <div>
              <strong>{data.approvedLeaveDays}</strong>
              <span>approved leave days</span>
            </div>
            <div>
              <strong>{data.pendingLeaves}</strong>
              <span>pending team requests</span>
            </div>
          </div>
        </section>
        <section className="table-card">
          <div className="table-card-header">
            <div>
              <h2>Leave approvals</h2>
              <p>
                {approvalCount} request{approvalCount === 1 ? "" : "s"} assigned
                to you
              </p>
            </div>
            <Link className="text-link" to="/leave">
              Review requests
            </Link>
          </div>
          {approvalCount === 0 ? (
            <div className="state-panel empty-state">
              <h3>You're all caught up</h3>
              <p>New team requests assigned to you will appear here.</p>
            </div>
          ) : (
            <div className="recent-list">
              {data.pendingApprovals.slice(0, 5).map((request) => (
                <div className="recent-row" key={request.id}>
                  <span className="avatar employee-avatar">
                    {initials(request.employeeName)}
                  </span>
                  <span>
                    <strong>{request.employeeName}</strong>
                    <small>
                      {request.leaveType} · {formatDate(request.startDate)} –{" "}
                      {formatDate(request.endDate)}
                    </small>
                  </span>
                  <span className="status-pill status-pending">Pending</span>
                </div>
              ))}
            </div>
          )}
        </section>
      </div>
      <div className="dashboard-quick-actions">
        <Link className="button button-secondary" to="/employees">
          View team
        </Link>
        <Link className="button button-secondary" to="/attendance">
          Team attendance
        </Link>
      </div>
    </PageFrame>
  );
}

function EmployeeDashboard({
  data,
  attendance,
  leaveRequests,
  emailVerified,
  mobileVerified,
}: {
  data: PersonalDashboard;
  attendance: Attendance[];
  leaveRequests: LeaveRequest[];
  emailVerified: boolean;
  mobileVerified: boolean;
}) {
  const recentAttendance = [...attendance]
    .sort((a, b) => b.attendanceDate.localeCompare(a.attendanceDate))
    .slice(0, 5);
  const recentRequests = [...leaveRequests]
    .sort((a, b) => b.requestedAt.localeCompare(a.requestedAt))
    .slice(0, 5);
  return (
    <PageFrame
      eyebrow="PERSONAL OVERVIEW"
      title="Dashboard"
      description={`Your attendance and leave at a glance, ${data.employeeName}.`}
    >
      <div className="stat-grid employee-stat-grid">
        <MetricCard
          label="Attendance"
          value={`${data.attendancePercent.toFixed(0)}%`}
          icon="clock"
          detail={`${data.workingDays} working days this month`}
        />
        <MetricCard
          label="Present days"
          value={data.presentDays}
          icon="check"
          detail={`${data.halfDays} half days this month`}
        />
        <MetricCard
          label="Absent days"
          value={data.absentDays}
          icon="pause"
          detail="This month"
        />
        <MetricCard
          label="Pending leave"
          value={data.pendingLeaves}
          icon="plane"
          detail="Requests awaiting a decision"
        />
      </div>
      <section className="table-card dashboard-verification">
        <VerificationBadge channel="Email" verified={emailVerified} />
        <VerificationBadge channel="Mobile" verified={mobileVerified} />
        <Link className="text-link" to="/profile">
          Review profile
        </Link>
      </section>
      <div className="dashboard-grid employee-dashboard-grid">
        <section className="table-card">
          <div className="table-card-header">
            <div>
              <h2>Recent attendance</h2>
              <p>This month's records</p>
            </div>
            <Link className="text-link" to="/attendance">
              View attendance
            </Link>
          </div>
          {recentAttendance.length === 0 ? (
            <div className="state-panel empty-state">
              <h3>No attendance records yet</h3>
              <p>Your records for this month will appear here.</p>
            </div>
          ) : (
            <div className="recent-list">
              {recentAttendance.map((record) => (
                <div className="recent-row" key={record.id}>
                  <span
                    className={`attendance-record-dot attendance-dot-${record.status.toLowerCase()}`}
                  />
                  <span>
                    <strong>{formatDate(record.attendanceDate)}</strong>
                    <small>
                      {record.checkIn
                        ? `Check in ${record.checkIn}`
                        : "No check-in time"}
                      {record.checkOut ? ` · Check out ${record.checkOut}` : ""}
                    </small>
                  </span>
                  <span
                    className={`status-pill status-${record.status.toLowerCase()}`}
                  >
                    {statusLabel(record.status)}
                  </span>
                </div>
              ))}
            </div>
          )}
        </section>
        <section className="table-card">
          <div className="table-card-header">
            <div>
              <h2>Leave balance</h2>
              <p>Available days for this year</p>
            </div>
            <Link className="text-link" to="/leave">
              Apply for leave
            </Link>
          </div>
          {data.leaveBalances.length === 0 ? (
            <div className="state-panel empty-state">
              <h3>No balance information</h3>
              <p>Leave balances are not available for your account yet.</p>
            </div>
          ) : (
            <div className="leave-type-list">
              {data.leaveBalances.map((balance) => (
                <div key={balance.leaveTypeId}>
                  <span>{balance.leaveType}</span>
                  <strong>{balance.remaining} days remaining</strong>
                </div>
              ))}
            </div>
          )}
        </section>
        <section className="table-card employee-leave-history">
          <div className="table-card-header">
            <div>
              <h2>Leave request history</h2>
              <p>Your latest requests</p>
            </div>
            <Link className="text-link" to="/leave">
              View leave
            </Link>
          </div>
          {recentRequests.length === 0 ? (
            <div className="state-panel empty-state">
              <h3>No leave requests yet</h3>
              <p>Leave requests you submit will appear here.</p>
              <Link className="text-link" to="/leave">
                Submit a request
              </Link>
            </div>
          ) : (
            <div className="recent-list">
              {recentRequests.map((request) => (
                <div className="recent-row" key={request.id}>
                  <span className="avatar employee-avatar">
                    <Icon name="plane" />
                  </span>
                  <span>
                    <strong>{request.leaveType}</strong>
                    <small>
                      {formatDate(request.startDate)} –{" "}
                      {formatDate(request.endDate)}
                    </small>
                  </span>
                  <span
                    className={`status-pill status-${request.status.toLowerCase()}`}
                  >
                    {statusLabel(request.status)}
                  </span>
                </div>
              ))}
            </div>
          )}
        </section>
      </div>
      <div className="dashboard-quick-actions">
        <Link className="button button-primary" to="/leave">
          Request leave
        </Link>
        <Link className="button button-secondary" to="/attendance">
          Open attendance
        </Link>
        <Link className="button button-secondary" to="/profile">
          View profile
        </Link>
      </div>
    </PageFrame>
  );
}

function DashboardEmpty({ message }: { message: string }) {
  return (
    <PageFrame title="Dashboard">
      <div className="state-panel empty-state">
        <p>{message}</p>
      </div>
    </PageFrame>
  );
}

function formatDate(value: string | null | undefined) {
  if (!value) return "—";
  const date = new Date(`${value.slice(0, 10)}T00:00:00`);
  return Number.isNaN(date.getTime())
    ? value
    : new Intl.DateTimeFormat(undefined, {
        day: "numeric",
        month: "short",
        year: "numeric",
      }).format(date);
}

function formatMonth(value: string) {
  const date = new Date(`${value}-01T00:00:00`);
  return Number.isNaN(date.getTime())
    ? value
    : new Intl.DateTimeFormat(undefined, { month: "short" }).format(date);
}

function initials(name: string) {
  return name
    .split(/\s+/)
    .slice(0, 2)
    .map((part) => part[0])
    .join("")
    .toUpperCase();
}

function statusLabel(status: string) {
  return status
    .toLowerCase()
    .replaceAll("_", " ")
    .replace(/\b\w/g, (letter) => letter.toUpperCase());
}
