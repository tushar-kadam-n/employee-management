import {
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
  type FormEvent,
} from "react";
import { getEmployees } from "../services/employees";
import {
  applyForLeave,
  cancelLeave,
  decideLeave,
  getLeaveBalances,
  getLeaveRequests,
  getLeaveTypes,
} from "../services/leaves";
import type { Employee } from "../types/employee";
import type {
  LeaveBalance,
  LeaveRequest,
  LeaveStatus,
  LeaveType,
} from "../types/modules";
import { getErrorMessage } from "../utils/errors";
import { PageFrame } from "./PageFrame";
import { Toast } from "../components/Toast";
import { Modal } from "../components/Modal";
import { useAuth } from "../contexts/AuthContext";
import { Pagination } from "../components/Pagination";
import { DEFAULT_PAGE_SIZE, getPageSlice } from "../utils/pagination";
import { useConfirmation } from "../contexts/ConfirmationContext";

type LeaveInput = {
  employeeId: number;
  leaveTypeId: number;
  startDate: string;
  endDate: string;
  reason: string;
};
type ToastMessage = { message: string; type: "success" | "error" };

function localDate() {
  const now = new Date();
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, "0")}-${String(now.getDate()).padStart(2, "0")}`;
}

function formatDate(value: string) {
  const date = new Date(`${value.slice(0, 10)}T00:00:00`);
  return Number.isNaN(date.getTime())
    ? value
    : new Intl.DateTimeFormat(undefined, {
        day: "numeric",
        month: "short",
        year: "numeric",
      }).format(date);
}

function labelStatus(status: LeaveStatus) {
  return status.charAt(0) + status.slice(1).toLowerCase();
}

export function LeavePage() {
  const { user } = useAuth();
  const confirm = useConfirmation();
  const canReview =
    user?.role === "ADMIN" || user?.role === "HR" || user?.role === "MANAGER";
  const canChooseApplicant = user?.role === "ADMIN" || user?.role === "HR";
  const [employees, setEmployees] = useState<Employee[]>([]);
  const [types, setTypes] = useState<LeaveType[]>([]);
  const [requests, setRequests] = useState<LeaveRequest[]>([]);
  const [balances, setBalances] = useState<LeaveBalance[]>([]);
  const [balanceYear, setBalanceYear] = useState(() => new Date().getFullYear());
  const [employeeId, setEmployeeId] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [requestError, setRequestError] = useState("");
  const [balanceError, setBalanceError] = useState("");
  const [balanceLoading, setBalanceLoading] = useState(false);
  const [savingApplication, setSavingApplication] = useState(false);
  const [applicationError, setApplicationError] = useState("");
  const [processingId, setProcessingId] = useState<number | null>(null);
  const processingLocked = useRef(false);
  const [rejecting, setRejecting] = useState<LeaveRequest | null>(null);
  const [statusFilter, setStatusFilter] = useState<"ALL" | LeaveStatus>("ALL");
  const [page, setPage] = useState(1);
  const [fromDate, setFromDate] = useState("");
  const [toDate, setToDate] = useState("");
  const [toast, setToast] = useState<ToastMessage | null>(null);

  const refreshRequests = useCallback(async () => {
    setRequestError("");
    try {
      setRequests(await getLeaveRequests());
    } catch (reason) {
      setRequestError(
        getErrorMessage(reason, "Unable to refresh leave requests."),
      );
    }
  }, []);

  const refresh = useCallback(async () => {
    setLoading(true);
    setError("");
    try {
      const [staff, leaveTypes, leaveRequests] = await Promise.all([
        getEmployees(),
        getLeaveTypes(),
        getLeaveRequests(),
      ]);
      setEmployees(staff);
      setTypes(leaveTypes);
      setRequests(leaveRequests);
      setEmployeeId(
        (current) => current || String(user?.employeeId ?? staff[0]?.id ?? ""),
      );
    } catch (reason) {
      setError(getErrorMessage(reason, "Unable to load leave management."));
    } finally {
      setLoading(false);
    }
  }, [user?.employeeId]);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  useEffect(() => {
    if (!employeeId) {
      setBalances([]);
      setBalanceError("");
      return;
    }
    let active = true;
    setBalances([]);
    setBalanceLoading(true);
    setBalanceError("");
    getLeaveBalances(Number(employeeId), balanceYear)
      .then((result) => {
        if (active) setBalances(result);
      })
      .catch((reason) => {
        if (active) {
          setBalances([]);
          setBalanceError(
            getErrorMessage(reason, "Unable to load leave balances."),
          );
        }
      })
      .finally(() => {
        if (active) setBalanceLoading(false);
      });
    return () => {
      active = false;
    };
  }, [employeeId, balanceYear]);

  const filteredRequests = useMemo(
    () =>
      requests.filter((request) => {
        const matchesStatus =
          statusFilter === "ALL" || request.status === statusFilter;
        const intersectsFrom = !fromDate || request.endDate >= fromDate;
        const intersectsTo = !toDate || request.startDate <= toDate;
        return matchesStatus && intersectsFrom && intersectsTo;
      }),
    [requests, statusFilter, fromDate, toDate],
  );
  const pageSlice = getPageSlice(filteredRequests, page, DEFAULT_PAGE_SIZE);
  useEffect(() => setPage(1), [statusFilter, fromDate, toDate]);
  const invalidDateRange = Boolean(fromDate && toDate && fromDate > toDate);
  const selectedEmployee = employees.find(
    (employee) => String(employee.id) === employeeId,
  );

  const submitApplication = async (input: LeaveInput): Promise<boolean> => {
    setApplicationError("");
    setSavingApplication(true);
    try {
      await applyForLeave(input);
      setToast({ message: "Leave request submitted.", type: "success" });
      await refreshRequests();
      return true;
    } catch (reason) {
      const message = getErrorMessage(reason, "Could not apply for leave.");
      setApplicationError(message);
      return false;
    } finally {
      setSavingApplication(false);
    }
  };

  const review = async (
    request: LeaveRequest,
    status: "APPROVED" | "REJECTED",
    reason?: string,
  ): Promise<boolean> => {
    if (processingLocked.current) return false;
    processingLocked.current = true;
    setProcessingId(request.id);
    try {
      await decideLeave(request.id, status, reason);
      setToast({
        message: `Leave request ${status.toLowerCase()}.`,
        type: "success",
      });
      if (rejecting?.id === request.id) setRejecting(null);
      await refreshRequests();
      if (status === "APPROVED" && employeeId === String(request.employeeId)) {
        setBalanceLoading(true);
        try {
          setBalances(
            await getLeaveBalances(
              request.employeeId,
              balanceYear,
            ),
          );
          setBalanceError("");
        } catch (reason) {
          setBalanceError(
            getErrorMessage(reason, "Unable to refresh leave balance."),
          );
        } finally {
          setBalanceLoading(false);
        }
      }
      return true;
    } catch (reason) {
      setToast({
        message: getErrorMessage(reason, "Could not review request."),
        type: "error",
      });
      return false;
    } finally {
      processingLocked.current = false;
      setProcessingId(null);
    }
  };

  const approve = async (request: LeaveRequest) => {
    if (!(await confirm({ title: "Approve leave request", message: `Approve ${request.employeeName}'s ${request.leaveType} request?`, confirmLabel: "Approve" }))) return;
    await review(request, "APPROVED");
  };

  const cancel = async (request: LeaveRequest) => {
    if (!(await confirm({ title: "Cancel leave request", message: "Cancel this pending leave request?", confirmLabel: "Cancel request", destructive: true }))) return;
    if (processingLocked.current) return;
    processingLocked.current = true;
    setProcessingId(request.id);
    try {
      await cancelLeave(request.id);
      setToast({ message: "Leave request cancelled.", type: "success" });
      await refreshRequests();
    } catch (reason) {
      setToast({
        message: getErrorMessage(reason, "Could not cancel request."),
        type: "error",
      });
    } finally {
      processingLocked.current = false;
      setProcessingId(null);
    }
  };

  if (loading)
    return (
      <PageFrame
        eyebrow="TIME OFF"
        title="Leave management"
        description="Submit leave requests, review decisions and track balances."
      >
        <div className="state-panel" role="status">
          <div className="spinner" />
          <p>Loading leave management…</p>
        </div>
      </PageFrame>
    );
  if (error)
    return (
      <PageFrame
        eyebrow="TIME OFF"
        title="Leave management"
        description="Submit leave requests, review decisions and track balances."
      >
        <div className="state-panel error-panel" role="alert">
          <p>{error}</p>
          <button
            className="button button-secondary"
            onClick={() => void refresh()}
          >
            Try again
          </button>
        </div>
      </PageFrame>
    );

  return (
    <PageFrame
      eyebrow="TIME OFF"
      title="Leave management"
      description="Submit leave requests, review decisions and track balances."
    >
      <section className="leave-balances">
        <div className="balances-heading">
          <div>
            <h2>Leave balances</h2>
            <p>
              {user?.role === "EMPLOYEE"
                ? `Your available days for ${balanceYear}.`
                : `Backend balances for ${selectedEmployee?.name ?? "the selected employee"}.`}
            </p>
          </div>
          {user?.role !== "EMPLOYEE" && (
            <label className="leave-balance-employee">
              Employee
              <select
                aria-label="Employee for leave balance"
                value={employeeId}
                onChange={(event) => setEmployeeId(event.target.value)}
              >
                <option value="">Select employee</option>
                {employees.map((employee) => (
                  <option key={employee.id} value={employee.id}>
                    {employee.name}
                  </option>
                ))}
              </select>
            </label>
          )}
        </div>
        {balanceError ? (
          <div className="leave-balance-message error-text" role="alert">
            {balanceError}
          </div>
        ) : balanceLoading ? (
          <div className="leave-balance-message" role="status">
            <span className="spinner" />
            Loading {balanceYear} balances…
          </div>
        ) : balances.length === 0 ? (
          <div className="leave-balance-message">
            {employeeId
              ? "No leave balance data is available."
              : "Select an employee to view current-year balances."}
          </div>
        ) : (
          <div className="balance-cards">
            {balances.map((balance) => (
              <article className="balance-card" key={balance.leaveTypeId}>
                <span>{balance.leaveType}</span>
                <strong>{balance.remaining}</strong>
                <small>
                  {balance.used} used of {balance.entitled} days
                </small>
              </article>
            ))}
          </div>
        )}
      </section>

      <div className="leave-grid">
        <section className="table-card leave-application-card">
          <div className="table-card-header">
            <div>
              <h2>Apply for leave</h2>
              <p>Requests remain pending until reviewed.</p>
            </div>
          </div>
          <LeaveApplicationForm
            employees={employees}
            types={types}
            saving={savingApplication}
            currentEmployeeId={user?.employeeId ?? null}
            canChooseEmployee={canChooseApplicant}
            selectedEmployeeId={employeeId}
            onEmployeeChange={setEmployeeId}
            serverError={applicationError}
            balanceError={balanceError}
            balances={balances}
            balancesLoading={balanceLoading}
            balancesYear={balanceYear}
            onBalanceYearChange={setBalanceYear}
            onClearServerError={() => setApplicationError("")}
            onSubmit={submitApplication}
          />
        </section>
        <section className="table-card leave-types-card">
          <div className="table-card-header">
            <div>
              <h2>Leave types</h2>
              <p>Configured annual allowances</p>
            </div>
          </div>
          {types.length === 0 ? (
            <div className="state-panel empty-state">
              <h3>No leave types configured</h3>
              <p>Ask an administrator to configure leave types.</p>
            </div>
          ) : (
            <div className="leave-type-list">
              {types.map((type) => (
                <div key={type.id}>
                  <span>{type.name}</span>
                  <strong>{type.annualAllowance} days</strong>
                </div>
              ))}
            </div>
          )}
        </section>
      </div>

      <section className="table-card leave-request-card">
        <div className="table-card-header">
          <div>
            <h2>Leave requests</h2>
            <p>
              {filteredRequests.length} of {requests.length} request
              {requests.length === 1 ? "" : "s"}{" "}
              {user?.role === "EMPLOYEE"
                ? "for your account"
                : user?.role === "MANAGER"
                  ? "in your team scope"
                  : "across the organization"}
            </p>
          </div>
        </div>
        <div
          className="leave-request-filters"
          aria-label="Filter leave requests"
        >
          <label>
            Status
            <select
              value={statusFilter}
              onChange={(event) =>
                setStatusFilter(event.target.value as "ALL" | LeaveStatus)
              }
            >
              <option value="ALL">All statuses</option>
              <option value="PENDING">Pending</option>
              <option value="APPROVED">Approved</option>
              <option value="REJECTED">Rejected</option>
              <option value="CANCELLED">Cancelled</option>
            </select>
          </label>
          <label>
            From date
            <input
              type="date"
              value={fromDate}
              max={toDate || undefined}
              onChange={(event) => setFromDate(event.target.value)}
            />
          </label>
          <label>
            To date
            <input
              type="date"
              value={toDate}
              min={fromDate || undefined}
              onChange={(event) => setToDate(event.target.value)}
            />
          </label>
          {(statusFilter !== "ALL" || fromDate || toDate) && (
            <button
              className="button button-secondary clear-leave-filters"
              onClick={() => {
                setStatusFilter("ALL");
                setFromDate("");
                setToDate("");
                setPage(1);
              }}
            >
              Clear filters
            </button>
          )}
        </div>
        {invalidDateRange ? (
          <div className="state-panel empty-state">
            <h3>Check the date range</h3>
            <p>“From date” must be on or before “To date”.</p>
          </div>
        ) : requestError ? (
          <div className="state-panel error-panel" role="alert">
            <p>{requestError}</p>
            <button
              className="button button-secondary"
              onClick={() => void refreshRequests()}
            >
              Retry requests
            </button>
          </div>
        ) : requests.length === 0 ? (
          <div className="state-panel empty-state">
            <h3>No leave requests</h3>
            <p>Requests visible to your account will appear here.</p>
          </div>
        ) : filteredRequests.length === 0 ? (
          <div className="state-panel empty-state">
            <h3>No matching requests</h3>
            <p>Adjust the filters to see other leave requests.</p>
          </div>
        ) : (
          <div className="table-scroll leave-request-table-scroll">
            <table className="leave-request-table">
              <thead>
                <tr>
                  <th>EMPLOYEE</th>
                  <th>TYPE</th>
                  <th>DATES</th>
                  <th>REASON</th>
                  <th>STATUS</th>
                  <th>ACTIONS</th>
                </tr>
              </thead>
              <tbody>
                {pageSlice.items.map((request) => {
                  const canDecide =
                    request.status === "PENDING" &&
                    canReview &&
                    (user?.role !== "MANAGER" ||
                      request.approverEmployeeId === user.employeeId);
                  const canCancel =
                    request.status === "PENDING" &&
                    (user?.role === "ADMIN" ||
                      user?.role === "HR" ||
                      request.employeeId === user?.employeeId);
                  const busy = processingId === request.id;
                  return (
                    <tr key={request.id}>
                      <td data-label="Employee">
                        <strong>{request.employeeName}</strong>
                        <small className="employee-email">
                          Submitted {formatDate(request.requestedAt)}
                        </small>
                        {request.status === "PENDING" && (
                          <small className="employee-email">
                            Awaiting {request.pendingApprovalFrom || "review"}
                          </small>
                        )}
                      </td>
                      <td data-label="Leave type">{request.leaveType}</td>
                      <td data-label="Dates">
                        {formatDate(request.startDate)} –{" "}
                        {formatDate(request.endDate)}
                      </td>
                      <td className="reason-cell" data-label="Reason">
                        {request.reason}
                        {request.decisionReason && (
                          <small className="employee-email leave-decision-reason">
                            Decision: {request.decisionReason}
                          </small>
                        )}
                      </td>
                      <td data-label="Status">
                        <span
                          className={`status-pill status-${request.status.toLowerCase()}`}
                        >
                          {labelStatus(request.status)}
                        </span>
                        {request.decidedAt && (
                          <small className="employee-email">
                            Reviewed {formatDate(request.decidedAt)}
                          </small>
                        )}
                      </td>
                      <td className="leave-actions-cell" data-label="Actions">
                        {canDecide ? (
                          <div className="review-actions">
                            <button
                              className="button button-secondary compact-button"
                              disabled={busy}
                              onClick={() => setRejecting(request)}
                            >
                              {busy ? "Working…" : "Reject"}
                            </button>
                            <button
                              className="button button-primary compact-button"
                              disabled={busy}
                              onClick={() => void approve(request)}
                            >
                              {busy ? "Working…" : "Approve"}
                            </button>
                          </div>
                        ) : canCancel ? (
                          <button
                            className="button button-secondary compact-button"
                            disabled={busy}
                            onClick={() => void cancel(request)}
                          >
                            {busy ? "Working…" : "Cancel"}
                          </button>
                        ) : (
                          <span className="muted-text">—</span>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
        {!invalidDateRange && !requestError && filteredRequests.length > 0 && (
          <Pagination {...pageSlice} totalItems={filteredRequests.length} itemLabel="leave requests" onPageChange={setPage} />
        )}
      </section>

      {rejecting && (
        <Modal
          title={`Reject ${rejecting.employeeName}’s request`}
          onClose={() => {
            if (processingId === null) setRejecting(null);
          }}
        >
          <RejectLeaveForm
            request={rejecting}
            saving={processingId === rejecting.id}
            onCancel={() => setRejecting(null)}
            onSubmit={(reason) => review(rejecting, "REJECTED", reason)}
          />
        </Modal>
      )}
      {toast && <Toast {...toast} onClose={() => setToast(null)} />}
    </PageFrame>
  );
}

function LeaveApplicationForm({
  employees,
  types,
  saving,
  currentEmployeeId,
  canChooseEmployee,
  selectedEmployeeId,
  onEmployeeChange,
  serverError,
  balanceError,
  balances,
  balancesLoading,
  balancesYear,
  onBalanceYearChange,
  onClearServerError,
  onSubmit,
}: {
  employees: Employee[];
  types: LeaveType[];
  saving: boolean;
  currentEmployeeId: number | null;
  canChooseEmployee: boolean;
  selectedEmployeeId: string;
  onEmployeeChange: (employeeId: string) => void;
  serverError: string;
  balanceError: string;
  balances: LeaveBalance[];
  balancesLoading: boolean;
  balancesYear: number;
  onBalanceYearChange: (year: number) => void;
  onClearServerError: () => void;
  onSubmit: (input: LeaveInput) => Promise<boolean>;
}) {
  const employeeId = selectedEmployeeId;
  const [typeId, setTypeId] = useState("");
  const [startDate, setStartDate] = useState("");
  const [endDate, setEndDate] = useState("");
  const [reason, setReason] = useState("");
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const submitLocked = useRef(false);
  const today = localDate();
  const selectedEmployee = employees.find(
    (employee) => String(employee.id) === employeeId,
  );
  const dateRangeInvalid = Boolean(startDate && endDate && endDate < startDate);
  const selectedBalance = balances.find(
    (balance) => balance.leaveTypeId === Number(typeId) && balance.leaveYear === balancesYear,
  );
  const requestedDays = startDate && endDate && !dateRangeInvalid
    ? Math.floor((Date.parse(`${endDate}T00:00:00Z`) - Date.parse(`${startDate}T00:00:00Z`)) / 86400000) + 1
    : 0;
  const exceedsBalance = Boolean(selectedBalance && requestedDays > selectedBalance.remaining);

  useEffect(() => {
    if (!typeId && types.length) setTypeId(String(types[0].id));
  }, [typeId, types]);

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (saving || submitting || submitLocked.current) return;
    setError("");
    if (startDate && startDate < today) {
      setError("The start date cannot be in the past.");
      return;
    }
    if (dateRangeInvalid) {
      setError("The end date must be on or after the start date.");
      return;
    }
    if (!employeeId || !typeId || !startDate || !endDate || !reason.trim()) {
      setError("Complete all required fields before submitting.");
      return;
    }
    if (requestedDays < 1) {
      setError("Leave duration must be at least one day.");
      return;
    }
    if (exceedsBalance && selectedBalance) {
      setError(`Insufficient leave balance. Available: ${selectedBalance.remaining} days. Requested: ${requestedDays} days.`);
      return;
    }
    submitLocked.current = true;
    setSubmitting(true);
    try {
      const success = await onSubmit({
        employeeId: Number(employeeId),
        leaveTypeId: Number(typeId),
        startDate,
        endDate,
        reason: reason.trim(),
      });
      if (success) {
        setStartDate("");
        setEndDate("");
        setReason("");
      }
    } finally {
      submitLocked.current = false;
      setSubmitting(false);
    }
  };

  const cannotApplyForSelf = !canChooseEmployee && !currentEmployeeId;
  return (
    <form
      className="employee-form leave-form leave-application-form"
      noValidate
      aria-busy={saving || submitting}
      onChange={() => {
        onClearServerError();
        setError("");
      }}
      onSubmit={(event) => void submit(event)}
    >
      {canChooseEmployee ? (
        <label>
          Employee <span className="required-mark">*</span>
          <select
            required
            value={employeeId}
            onChange={(event) => onEmployeeChange(event.target.value)}
          >
            <option value="">Select employee</option>
            {employees.map((employee) => (
              <option key={employee.id} value={employee.id}>
                {employee.name}
              </option>
            ))}
          </select>
        </label>
      ) : (
        <p className="form-intro">
          Requesting leave for {selectedEmployee?.name ?? "your account"}.
        </p>
      )}
      {cannotApplyForSelf && (
        <p className="inline-form-note" role="status">
          Your account is not linked to an employee record. Contact HR to
          request leave.
        </p>
      )}
      {!employees.length && !cannotApplyForSelf && (
        <p className="inline-form-note" role="status">
          No employee records are available for a leave request.
        </p>
      )}
      <label>
        Leave type <span className="required-mark">*</span>
        <select
          required
          value={typeId}
          onChange={(event) => setTypeId(event.target.value)}
        >
          <option value="">Select leave type</option>
          {types.map((type) => (
            <option key={type.id} value={type.id}>
              {type.name}
            </option>
          ))}
        </select>
      </label>
      <div className="form-grid leave-date-fields">
        <label>
          From <span className="required-mark">*</span>
          <input
            required
            type="date"
            min={today}
            value={startDate}
            aria-invalid={dateRangeInvalid}
            onChange={(event) => {
              const value = event.target.value;
              setStartDate(value);
              if (value) onBalanceYearChange(Number(value.slice(0, 4)));
            }}
          />
        </label>
        <label>
          To <span className="required-mark">*</span>
          <input
            required
            type="date"
            min={startDate || today}
            value={endDate}
            aria-invalid={dateRangeInvalid}
            onChange={(event) => setEndDate(event.target.value)}
          />
        </label>
      </div>
      {selectedBalance && (
        <div className={`leave-balance-estimate ${exceedsBalance ? "is-invalid" : ""}`} role="status" aria-live="polite">
          {balancesLoading ? <span>Refreshing balance…</span> : <>
            <span>Available: <strong>{selectedBalance.remaining} days</strong></span>
            {requestedDays > 0 && <><span>Requested: <strong>{requestedDays} {requestedDays === 1 ? "day" : "days"}</strong></span><span>Remaining: <strong>{selectedBalance.remaining - requestedDays} days</strong></span></>}
          </>}
        </div>
      )}
      {balanceError && (
        <div className="employee-form-server-error" role="alert">
          Unable to verify the available leave balance. Refresh balances before
          submitting this request.
        </div>
      )}
      <label>
        Reason <span className="required-mark">*</span>
        <textarea
          required
          rows={3}
          maxLength={2000}
          value={reason}
          onChange={(event) => setReason(event.target.value)}
        />
        <small className="field-hint">{reason.length}/2,000 characters</small>
      </label>
      {error && (
        <div className="employee-form-server-error" role="alert">
          {error}
        </div>
      )}
      {serverError && (
        <div className="employee-form-server-error" role="alert">
          {serverError}
        </div>
      )}
      <button
        className="button button-primary"
        disabled={
          saving ||
          submitting ||
          cannotApplyForSelf ||
          balancesLoading ||
          Boolean(balanceError) ||
          !selectedBalance ||
          exceedsBalance ||
          !employees.length ||
          !types.length
        }
      >
        {saving || submitting ? "Submitting…" : "Submit request"}
      </button>
    </form>
  );
}

function RejectLeaveForm({
  request,
  saving,
  onCancel,
  onSubmit,
}: {
  request: LeaveRequest;
  saving: boolean;
  onCancel: () => void;
  onSubmit: (reason: string) => Promise<boolean>;
}) {
  const [reason, setReason] = useState("");
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const locked = useRef(false);
  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (saving || submitting || locked.current) return;
    if (!reason.trim()) {
      setError("A rejection reason is required.");
      return;
    }
    locked.current = true;
    setSubmitting(true);
    setError("");
    try {
      const success = await onSubmit(reason.trim());
      if (!success)
        setError(
          "The request could not be rejected. Review your access and try again.",
        );
    } finally {
      locked.current = false;
      setSubmitting(false);
    }
  };
  return (
    <form
      className="employee-form reject-leave-form"
      noValidate
      onSubmit={(event) => void submit(event)}
    >
      <p className="form-intro">
        Rejecting {request.leaveType} for {formatDate(request.startDate)} –{" "}
        {formatDate(request.endDate)}. A reason is required.
      </p>
      <label>
        Rejection reason <span className="required-mark">*</span>
        <textarea
          required
          autoFocus
          rows={4}
          value={reason}
          onChange={(event) => setReason(event.target.value)}
        />
      </label>
      {error && (
        <div className="employee-form-server-error" role="alert">
          {error}
        </div>
      )}
      <div className="form-actions">
        <button
          type="button"
          className="button button-secondary"
          onClick={onCancel}
          disabled={saving || submitting}
        >
          Keep request
        </button>
        <button
          className="button button-primary"
          disabled={saving || submitting || !reason.trim()}
        >
          {saving || submitting ? "Rejecting…" : "Reject request"}
        </button>
      </div>
    </form>
  );
}
