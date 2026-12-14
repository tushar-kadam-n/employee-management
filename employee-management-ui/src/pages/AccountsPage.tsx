import { useCallback, useEffect, useMemo, useRef, useState, type FormEvent } from "react";
import { EmailField } from "../components/EmailField";
import { Icon } from "../components/Icon";
import { Modal } from "../components/Modal";
import { Pagination } from "../components/Pagination";
import { SearchInput } from "../components/SearchInput";
import { VerificationBadge } from "../components/VerificationBadge";
import { Toast } from "../components/Toast";
import { createAccount, getAccounts, resendAccountSetup, updateAccountRole, updateAccountStatus, type AccountCreate } from "../services/accounts";
import { getEmployees } from "../services/employees";
import type { UserAccount, UserRole } from "../types/auth";
import type { Employee } from "../types/employee";
import { DEFAULT_PAGE_SIZE, getPageSlice } from "../utils/pagination";
import { getErrorMessage, getFieldErrors } from "../utils/errors";
import { emailValidationError } from "../utils/email";
import { PageFrame } from "./PageFrame";
import { useConfirmation } from "../contexts/ConfirmationContext";

const accountRoles: UserRole[] = ["ADMIN", "HR", "MANAGER"];
type ToastMessage = { message: string; type: "success" | "error" };

export function AccountsPage() {
  const confirm = useConfirmation();
  const [accounts, setAccounts] = useState<UserAccount[]>([]);
  const [employees, setEmployees] = useState<Employee[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [query, setQuery] = useState("");
  const [role, setRole] = useState("ALL");
  const [status, setStatus] = useState("ALL");
  const [emailVerification, setEmailVerification] = useState("ALL");
  const [mobileVerification, setMobileVerification] = useState("ALL");
  const [page, setPage] = useState(1);
  const [open, setOpen] = useState(false);
  const [saving, setSaving] = useState(false);
  const [resendingId, setResendingId] = useState<number | null>(null);
  const saveLocked = useRef(false);
  const [toast, setToast] = useState<ToastMessage | null>(null);

  const refresh = useCallback(async () => {
    setLoading(true);
    try {
      const [users, staff] = await Promise.all([getAccounts(), getEmployees()]);
      setAccounts(users);
      setEmployees(staff);
      setError("");
    } catch (reason) {
      setError(getErrorMessage(reason, "Unable to load accounts."));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const visible = useMemo(
    () =>
      accounts.filter(
        (account) =>
          (!query || account.email.toLowerCase().includes(query.toLowerCase())) &&
          (role === "ALL" || account.role === role) &&
          (status === "ALL" || account.enabled === (status === "ACTIVE")) &&
          (emailVerification === "ALL" ||
            account.emailVerified === (emailVerification === "VERIFIED")) &&
          (mobileVerification === "ALL" ||
            account.mobileVerified === (mobileVerification === "VERIFIED")),
      ),
    [accounts, query, role, status, emailVerification, mobileVerification],
  );
  const pageSlice = getPageSlice(visible, page, DEFAULT_PAGE_SIZE);

  const resetFilters = (update: () => void) => {
    update();
    setPage(1);
  };

  const save = async (input: AccountCreate) => {
    if (saveLocked.current) return;
    saveLocked.current = true;
    setSaving(true);
    try {
      const result = await createAccount(input);
      setOpen(false);
      setToast({ message: result.message, type: result.setupEmailSent ? "success" : "error" });
      await refresh();
    } catch (reason) {
      if (!Object.keys(getFieldErrors(reason)).length) setToast({ message: getErrorMessage(reason, "Could not create account."), type: "error" });
      throw reason;
    } finally {
      saveLocked.current = false;
      setSaving(false);
    }
  };

  const resendSetup = async (account: UserAccount) => {
    if (resendingId !== null) return;
    setResendingId(account.id);
    try {
      const result = await resendAccountSetup(account.id);
      setToast({ message: result.message, type: "success" });
      await refresh();
    } catch (reason) {
      setToast({ message: getErrorMessage(reason, "Could not resend the setup email."), type: "error" });
    } finally {
      setResendingId(null);
    }
  };

  const changeRole = async (account: UserAccount, next: UserRole) => {
    if (next === "EMPLOYEE" && !account.employeeId) {
      setToast({ message: "Provision employee accounts from the linked employee profile.", type: "error" });
      return;
    }
    try {
      await updateAccountRole(account.id, next);
      setToast({ message: "Role updated. The account must sign in again.", type: "success" });
      await refresh();
    } catch (reason) {
      setToast({ message: getErrorMessage(reason, "Unable to update role."), type: "error" });
    }
  };

  const changeStatus = async (account: UserAccount) => {
    if (account.enabled && !(await confirm({ title: "Disable account", message: `Disable ${account.email}? This revokes their sessions.`, confirmLabel: "Disable account", destructive: true }))) return;
    try {
      await updateAccountStatus(account.id, !account.enabled);
      setToast({ message: `Account ${account.enabled ? "disabled" : "enabled"}.`, type: "success" });
      await refresh();
    } catch (reason) {
      setToast({ message: getErrorMessage(reason, "Unable to update account status."), type: "error" });
    }
  };

  return (
    <PageFrame
      eyebrow="SECURITY"
      title="User accounts"
      description="Manage sign-in access and roles. Employee accounts are provisioned from their employee profile."
      action={<button className="button button-primary" onClick={() => setOpen(true)}><Icon name="plus" /> Add account</button>}
    >
      <section className="table-card">
        <div className="table-card-header">
          <div><h2>Accounts</h2><p>{visible.length} of {accounts.length} accounts</p></div>
        </div>
        <div className="account-filters">
          <SearchInput label="Search accounts by email" placeholder="Search email" value={query} onChange={(value) => resetFilters(() => setQuery(value))} className="account-search-field" />
          <select aria-label="Filter by role" value={role} onChange={(event) => resetFilters(() => setRole(event.target.value))}><option value="ALL">All roles</option>{[...accountRoles, "EMPLOYEE" as UserRole].map((value) => <option key={value}>{value}</option>)}</select>
          <select aria-label="Filter by status" value={status} onChange={(event) => resetFilters(() => setStatus(event.target.value))}><option value="ALL">All statuses</option><option value="ACTIVE">Active</option><option value="DISABLED">Disabled</option></select>
          <select aria-label="Filter by email verification" value={emailVerification} onChange={(event) => resetFilters(() => setEmailVerification(event.target.value))}><option value="ALL">All email states</option><option value="VERIFIED">Email verified</option><option value="UNVERIFIED">Email pending</option></select>
          <select aria-label="Filter by mobile verification" value={mobileVerification} onChange={(event) => resetFilters(() => setMobileVerification(event.target.value))}><option value="ALL">All mobile states</option><option value="VERIFIED">Mobile verified</option><option value="UNVERIFIED">Mobile pending</option></select>
        </div>
        {error ? (
          <div className="state-panel error-panel" role="alert"><p>{error}</p><button className="button button-secondary" onClick={() => void refresh()}>Retry</button></div>
        ) : loading ? (
          <div className="state-panel" role="status"><div className="spinner" /><p>Loading accounts…</p></div>
        ) : visible.length === 0 ? (
          <div className="state-panel empty-state"><h3>No matching accounts</h3><p>Adjust the filters or create a new account.</p></div>
        ) : (
          <>
            <div className="table-scroll">
              <table>
                <thead><tr><th>ACCOUNT</th><th>ROLE</th><th>EMPLOYEE</th><th>VERIFICATION</th><th>LAST LOGIN</th><th>STATUS</th><th>ACTIONS</th></tr></thead>
                <tbody>{pageSlice.items.map((account) => {
                  const employee = employees.find((person) => person.id === account.employeeId);
                  return <tr key={account.id}>
                    <td><strong>{account.email}</strong></td>
                    <td><select aria-label={`Role for ${account.email}`} value={account.role} onChange={(event) => void changeRole(account, event.target.value as UserRole)}>{(account.employeeId || account.role === "EMPLOYEE" ? [...accountRoles, "EMPLOYEE" as UserRole] : accountRoles).map((item) => <option key={item}>{item}</option>)}</select></td>
                    <td>{employee?.name ?? <span className="muted-text">Not linked</span>}</td>
                    <td><div className="verification-status-list"><VerificationBadge channel="Email" verified={account.emailVerified} /><VerificationBadge channel="Mobile" verified={account.mobileVerified} /></div></td>
                    <td>{account.lastLoginAt ? new Date(account.lastLoginAt).toLocaleString() : "Never"}</td>
                    <td><span className={`status-pill ${account.enabled ? "status-active" : "status-inactive"}`}>{account.enabled ? "Active" : "Disabled"}</span></td>
                    <td><div className="account-row-actions">{account.setupRequired && <button className="button button-secondary" disabled={resendingId !== null} onClick={() => void resendSetup(account)}>{resendingId === account.id ? "Sending…" : "Resend setup"}</button>}<button className="button button-secondary" onClick={() => void changeStatus(account)}>{account.enabled ? "Disable" : "Enable"}</button></div></td>
                  </tr>;
                })}</tbody>
              </table>
            </div>
            <Pagination {...pageSlice} totalItems={visible.length} itemLabel="accounts" onPageChange={setPage} />
          </>
        )}
      </section>
      {open && <Modal title="Create account" onClose={() => { if (!saving) setOpen(false); }}><AccountForm accounts={accounts} employees={employees} saving={saving} onCancel={() => setOpen(false)} onSubmit={save} /></Modal>}
      {toast && <Toast {...toast} onClose={() => setToast(null)} />}
    </PageFrame>
  );
}

function AccountForm({ accounts, employees, saving, onCancel, onSubmit }: { accounts: UserAccount[]; employees: Employee[]; saving: boolean; onCancel: () => void; onSubmit: (input: AccountCreate) => Promise<void> }) {
  const [email, setEmail] = useState("");
  const [name, setName] = useState("");
  const [role, setRole] = useState<UserRole>("HR");
  const [employeeId, setEmployeeId] = useState<number | null>(null);
  const [serverErrors, setServerErrors] = useState<Record<string, string>>({});
  const [submitted, setSubmitted] = useState(false);
  const nameError = submitted && !name.trim() ? "Enter a display name." : "";

  const submit = (event: FormEvent) => {
    event.preventDefault();
    setSubmitted(true);
    if (saving || emailValidationError(email, true, 190) || !name.trim()) return;
    if ((role === "MANAGER" || role === "EMPLOYEE") && employeeId === null) {
      setServerErrors({ employeeId: "Select an employee for Manager and Employee accounts." });
      return;
    }
    setServerErrors({});
    void onSubmit({ email: email.trim().toLowerCase(), displayName: name.trim(), role, employeeId }).catch((reason) => {
      const fields = getFieldErrors(reason);
      setServerErrors(fields);
    });
  };

  return <form className="employee-form" noValidate onSubmit={submit}>
    <p className="form-intro">The account holder receives a secure setup link and chooses their own password. Manager and Employee accounts must be linked to an employee record.</p>
    <EmailField required maxLength={190} submitted={submitted} value={email} onChange={setEmail} />
    {serverErrors.email && <small className="field-error" role="alert">{serverErrors.email}</small>}
    <label htmlFor="account-display-name">Display name <span className="required-mark" aria-hidden="true">*</span><input id="account-display-name" required maxLength={150} aria-invalid={Boolean(nameError)} value={name} onChange={(event) => setName(event.target.value)} /></label>
    {nameError && <small className="field-error" role="alert">{nameError}</small>}
    <label>Employee association{(role === "MANAGER" || role === "EMPLOYEE") && <span className="required-mark" aria-hidden="true">*</span>}<select aria-required={role === "MANAGER" || role === "EMPLOYEE"} value={employeeId ?? ""} onChange={(event) => { const id = event.target.value ? Number(event.target.value) : null; setEmployeeId(id); const employee = employees.find((item) => item.id === id); if (employee) { setEmail(employee.email ?? ""); setName(employee.name); } setServerErrors({}); }}><option value="">{role === "MANAGER" || role === "EMPLOYEE" ? "Select employee" : "Standalone account"}</option>{employees.filter((employee) => !accounts.some((account) => account.employeeId === employee.id)).map((employee) => <option key={employee.id} value={employee.id}>{employee.name}{employee.email ? ` · ${employee.email}` : " · no email"}</option>)}</select></label>
    <label>Role <span className="required-mark" aria-hidden="true">*</span><select required value={role} onChange={(event) => { setRole(event.target.value as UserRole); setServerErrors({}); }}>{[...accountRoles, "EMPLOYEE" as UserRole].map((item) => <option key={item}>{item}</option>)}</select></label>
    {serverErrors.employeeId && <small className="field-error" role="alert">{serverErrors.employeeId}</small>}
    <div className="form-actions"><button type="button" className="button button-secondary" onClick={onCancel} disabled={saving}>Cancel</button><button className="button button-primary" disabled={saving}>{saving ? "Creating…" : "Create account"}</button></div>
  </form>;
}
