import { useCallback, useEffect, useRef, useState, type ReactNode } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { EmployeeForm } from "../components/EmployeeForm";
import { EmployeeTable } from "../components/EmployeeTable";
import { Icon } from "../components/Icon";
import { Modal } from "../components/Modal";
import { Toast } from "../components/Toast";
import { VerificationBadge } from "../components/VerificationBadge";
import { useAuth } from "../contexts/AuthContext";
import { useConfirmation } from "../contexts/ConfirmationContext";
import { createAccount, getAccounts } from "../services/accounts";
import { getDepartments } from "../services/departments";
import { getDesignations } from "../services/designations";
import {
  createEmployee,
  deleteEmployee,
  getEmployee,
  getEmployees,
  setEmployeeStatus,
  updateEmployee,
} from "../services/employees";
import type { Employee, EmployeeInput } from "../types/employee";
import type { UserAccount, UserRole } from "../types/auth";
import type { Department, Designation } from "../types/modules";
import { getErrorMessage, getFieldErrors } from "../utils/errors";
import { PageFrame } from "./PageFrame";

type ToastMessage = { message: string; type: "success" | "error" };

export function EmployeesPage() {
  const { user } = useAuth();
  const confirm = useConfirmation();
  const canManage = user?.role === "ADMIN" || user?.role === "HR";
  const [employees, setEmployees] = useState<Employee[]>([]);
  const [departments, setDepartments] = useState<Department[]>([]);
  const [designations, setDesignations] = useState<Designation[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [formOpen, setFormOpen] = useState(false);
  const [editing, setEditing] = useState<Employee | null>(null);
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState("");
  const [formFieldErrors, setFormFieldErrors] = useState<Record<string, string>>({});
  const saveLocked = useRef(false);
  const [toast, setToast] = useState<ToastMessage | null>(null);

  const refresh = useCallback(async () => {
    setLoading(true);
    setError("");
    try {
      const [staff, depts, roles] = canManage
        ? await Promise.all([
            getEmployees(),
            getDepartments(),
            getDesignations(),
          ])
        : [await getEmployees(), [] as Department[], [] as Designation[]];
      setEmployees(staff);
      setDepartments(depts);
      setDesignations(roles);
    } catch (reason) {
      setError(getErrorMessage(reason, "Unable to load employees."));
    } finally {
      setLoading(false);
    }
  }, [canManage]);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const openCreate = () => {
    setEditing(null);
    setFormError("");
    setFormFieldErrors({});
    setFormOpen(true);
  };

  const edit = async (employee: Employee) => {
    try {
      setFormError("");
      setFormFieldErrors({});
      setEditing(await getEmployee(employee.id));
      setFormOpen(true);
    } catch (reason) {
      setToast({
        message: getErrorMessage(reason, "Could not load employee details."),
        type: "error",
      });
    }
  };

  const save = async (input: EmployeeInput) => {
    if (saveLocked.current) return;
    saveLocked.current = true;
    setSaving(true);
    setFormError("");
    setFormFieldErrors({});
    try {
      if (editing) await updateEmployee(editing.id, input);
      else await createEmployee(input);
      setToast({
        message: editing ? "Employee updated." : "Employee added.",
        type: "success",
      });
      setFormOpen(false);
      await refresh();
    } catch (reason) {
      const fieldErrors = getFieldErrors(reason);
      setFormFieldErrors(fieldErrors);
      if (fieldErrors.reportingManagerId) {
        void getEmployees().then(setEmployees).catch(() => undefined);
      }
      if (!Object.keys(fieldErrors).length) {
        setToast({ message: getErrorMessage(reason, "Could not save employee."), type: "error" });
      }
    } finally {
      saveLocked.current = false;
      setSaving(false);
    }
  };

  const remove = async (employee: Employee) => {
    if (!(await confirm({ title: "Delete employee", message: `Delete ${employee.name}? Employee attendance or leave records prevent permanent deletion.`, confirmLabel: "Delete employee", destructive: true }))) return;
    try {
      await deleteEmployee(employee.id);
      setToast({ message: "Employee deleted.", type: "success" });
      await refresh();
    } catch (reason) {
      setToast({
        message: getErrorMessage(reason, "Could not delete employee."),
        type: "error",
      });
    }
  };

  const toggleStatus = async (employee: Employee) => {
    const status =
      employee.employmentStatus === "ACTIVE" ? "INACTIVE" : "ACTIVE";
    try {
      await setEmployeeStatus(employee.id, status);
      setToast({
        message: `Employee ${status === "ACTIVE" ? "activated" : "deactivated"}.`,
        type: "success",
      });
      await refresh();
    } catch (reason) {
      setToast({
        message: getErrorMessage(reason, "Could not update employee status."),
        type: "error",
      });
    }
  };

  const activeCount = employees.filter(
    (employee) => employee.employmentStatus === "ACTIVE",
  ).length;
  return (
    <PageFrame
      eyebrow="PEOPLE DIRECTORY"
      title="Employees"
      description={
        canManage
          ? "Manage employee records and employment status."
          : "View employee information for your team."
      }
      action={
        canManage && (
          <button className="button button-primary" onClick={openCreate}>
            <Icon name="plus" /> Add employee
          </button>
        )
      }
    >
      <section className="summary-card employee-directory-summary">
        <div className="summary-icon">
          <Icon name="users" />
        </div>
        <div>
          <p>
            {user?.role === "MANAGER"
              ? "Employees in your team"
              : "Employees in view"}
          </p>
          <div className="summary-number">
            {loading ? "—" : employees.length}
          </div>
        </div>
        <span className="summary-caption">
          {loading ? "Loading status…" : `${activeCount} active`}
        </span>
      </section>
      <section className="table-card employee-directory-card">
        <div className="table-card-header">
          <div>
            <h2>Employee directory</h2>
            <p>
              Search by name, email or employee ID. Refine the list with
              filters.
            </p>
          </div>
          <span className="count-pill">
            {loading ? "Loading" : `${employees.length} employees`}
          </span>
        </div>
        {error ? (
          <div className="state-panel error-panel" role="alert">
            <h3>Unable to load employee data</h3>
            <p>{error}</p>
            <button
              className="button button-secondary"
              onClick={() => void refresh()}
            >
              Try again
            </button>
          </div>
        ) : (
          <EmployeeTable
            employees={employees}
            departments={departments}
            designations={designations}
            loading={loading}
            canManage={canManage}
            onEdit={(employee) => void edit(employee)}
            onDelete={(employee) => void remove(employee)}
            onStatusChange={(employee) => void toggleStatus(employee)}
          />
        )}
      </section>
      {formOpen && (
        <Modal
          title={editing ? "Edit employee" : "Add employee"}
          onClose={() => {
            if (!saving) setFormOpen(false);
          }}
        >
          <EmployeeForm
            initialEmployee={editing}
            employees={employees}
            departments={departments}
            designations={designations}
            saving={saving}
            serverError={formError}
            serverFieldErrors={formFieldErrors}
            onClearServerError={() => { setFormError(""); setFormFieldErrors({}); }}
            onCancel={() => setFormOpen(false)}
            onSubmit={save}
          />
        </Modal>
      )}
      {toast && (
        <Toast
          message={toast.message}
          type={toast.type}
          onClose={() => setToast(null)}
        />
      )}
    </PageFrame>
  );
}

export function EmployeeDetailPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const { user } = useAuth();
  const canManage = user?.role === "ADMIN" || user?.role === "HR";
  const canViewAccount = user?.role === "ADMIN";
  const numericId = Number(id);
  const [employee, setEmployee] = useState<Employee | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [account, setAccount] = useState<UserAccount | null>(null);
  const [accountLoading, setAccountLoading] = useState(false);
  const [accountError, setAccountError] = useState("");
  const [provisioningAccount, setProvisioningAccount] = useState(false);
  const [provisioningRole, setProvisioningRole] = useState<UserRole>("EMPLOYEE");
  const [provisioningOpen, setProvisioningOpen] = useState(false);
  const accountProvisionLocked = useRef(false);
  const [formOpen, setFormOpen] = useState(false);
  const [employees, setEmployees] = useState<Employee[]>([]);
  const [departments, setDepartments] = useState<Department[]>([]);
  const [designations, setDesignations] = useState<Designation[]>([]);
  const [loadingFormData, setLoadingFormData] = useState(false);
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState("");
  const [formFieldErrors, setFormFieldErrors] = useState<Record<string, string>>({});
  const saveLocked = useRef(false);
  const [toast, setToast] = useState<ToastMessage | null>(null);

  useEffect(() => {
    let active = true;
    setEmployee(null);
    setAccount(null);
    setError("");
    setAccountError("");
    if (!id || !Number.isInteger(numericId) || numericId < 1) {
      setError("Employee not found.");
      setLoading(false);
      return () => {
        active = false;
      };
    }
    setLoading(true);
    void getEmployee(numericId)
      .then((result) => {
        if (active) setEmployee(result);
      })
      .catch((reason) => {
        if (active)
          setError(getErrorMessage(reason, "Could not load employee details."));
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    if (canViewAccount) {
      setAccountLoading(true);
      void getAccounts()
        .then((accounts) => {
          if (active)
            setAccount(
              accounts.find((item) => item.employeeId === numericId) ?? null,
            );
        })
        .catch((reason) => {
          if (active)
            setAccountError(
              getErrorMessage(reason, "Account details are unavailable."),
            );
        })
        .finally(() => {
          if (active) setAccountLoading(false);
        });
    } else setAccountLoading(false);
    return () => {
      active = false;
    };
  }, [id, numericId, canViewAccount]);

  const openEdit = async () => {
    if (!employee) return;
    setLoadingFormData(true);
    setFormError("");
    setFormFieldErrors({});
    try {
      const [staff, depts, roles] = await Promise.all([
        getEmployees(),
        getDepartments(),
        getDesignations(),
      ]);
      setEmployees(staff);
      setDepartments(depts);
      setDesignations(roles);
      setFormOpen(true);
    } catch (reason) {
      setToast({
        message: getErrorMessage(reason, "Unable to open employee editor."),
        type: "error",
      });
    } finally {
      setLoadingFormData(false);
    }
  };

  const provisionEmployeeAccount = async () => {
    if (!employee?.email || account || accountProvisionLocked.current) return;
    accountProvisionLocked.current = true;
    setProvisioningAccount(true);
    try {
      const result = await createAccount({
        email: employee.email,
        displayName: employee.name,
        role: provisioningRole,
        employeeId: employee.id,
      });
      setAccount(result.account);
      setProvisioningOpen(false);
      setToast({ message: result.message, type: result.setupEmailSent ? "success" : "error" });
    } catch (reason) {
      setToast({ message: getErrorMessage(reason, "Could not set up the account."), type: "error" });
    } finally {
      accountProvisionLocked.current = false;
      setProvisioningAccount(false);
    }
  };

  const save = async (input: EmployeeInput) => {
    if (!employee || saveLocked.current) return;
    saveLocked.current = true;
    setSaving(true);
    setFormError("");
    setFormFieldErrors({});
    try {
      const updated = await updateEmployee(employee.id, input);
      setEmployee(updated);
      setFormOpen(false);
      setToast({ message: "Employee updated.", type: "success" });
      if (canViewAccount) {
        try {
          setAccount(
            (await getAccounts()).find(
              (item) => item.employeeId === updated.id,
            ) ?? null,
          );
        } catch (reason) {
          setAccountError(
            getErrorMessage(reason, "Account details are unavailable."),
          );
        }
      }
    } catch (reason) {
      const fieldErrors = getFieldErrors(reason);
      setFormFieldErrors(fieldErrors);
      if (fieldErrors.reportingManagerId) {
        void getEmployees().then(setEmployees).catch(() => undefined);
      }
      if (!Object.keys(fieldErrors).length) {
        setToast({ message: getErrorMessage(reason, "Could not save employee."), type: "error" });
      }
    } finally {
      saveLocked.current = false;
      setSaving(false);
    }
  };

  if (loading)
    return (
      <PageFrame title="Employee details">
        <div className="state-panel" role="status">
          <div className="spinner" />
          <p>Loading employee…</p>
        </div>
      </PageFrame>
    );
  if (error)
    return (
      <PageFrame title="Employee details">
        <div className="state-panel error-panel" role="alert">
          <p>{error}</p>
          <Link className="button button-secondary" to="/employees">
            Back to employees
          </Link>
        </div>
      </PageFrame>
    );
  if (!employee)
    return (
      <PageFrame title="Employee details">
        <div className="state-panel empty-state">
          <p>Employee details are not available.</p>
        </div>
      </PageFrame>
    );

  return (
    <>
      <PageFrame
        eyebrow="EMPLOYEE RECORD"
        title={employee.name}
        description="Employee profile and employment information."
        action={
          <div className="employee-detail-actions">
            <button
              className="button button-secondary"
              onClick={() => navigate("/employees")}
            >
              Back to employees
            </button>
            {canManage && (
              <button
                className="button button-primary"
                disabled={loadingFormData}
                onClick={() => void openEdit()}
              >
                <Icon name="edit" />
                {loadingFormData ? "Loading…" : "Edit employee"}
              </button>
            )}
          </div>
        }
      >
        <div className="employee-profile-identity table-card">
          <span className="avatar detail-avatar">
            {employee.name
              .trim()
              .split(/\s+/)
              .slice(0, 2)
              .map((part) => part[0]?.toUpperCase())
              .join("")}
          </span>
          <div className="employee-profile-heading">
            <h2>{employee.name}</h2>
            <p>
              {employee.designation || "Employee"}
              {employee.department ? ` · ${employee.department}` : ""}
            </p>
            <span className="id-text">Employee #{employee.id}</span>
          </div>
          <span
            className={`status-pill status-${employee.employmentStatus.toLowerCase()}`}
          >
            {employee.employmentStatus === "ACTIVE" ? "Active" : "Inactive"}
          </span>
        </div>

        <div className="employee-profile-grid">
          <InfoSection
            title="Personal information"
            fields={[
              ["First name", employee.firstName],
              ["Last name", employee.lastName],
              ["Date of birth", formatDate(employee.dateOfBirth)],
              ["Gender", employee.gender],
            ]}
          />
          <InfoSection
            title="Employment information"
            fields={[
              ["Date joined", formatDate(employee.dateOfJoining)],
              ["Employment type", formatEnum(employee.employmentType)],
              [
                "Employment status",
                employee.employmentStatus === "ACTIVE" ? "Active" : "Inactive",
              ],
              ["Reporting manager", employee.reportingManagerName],
            ]}
          />
          <InfoSection
            title="Department and designation"
            fields={[
              ["Department", employee.department],
              ["Designation", employee.designation],
            ]}
          />
          <InfoSection
            title="Contact information"
            fields={[
              ["Email", employee.email],
              ["Phone", employee.phoneNumber],
              ["Address", employee.address],
            ]}
          />
          {canViewAccount ? (
            <section className="table-card employee-info-section">
              <div className="table-card-header">
                <div>
                  <h2>Account information</h2>
                  <p>Sign-in access and verification</p>
                </div>
                <Link className="text-link" to="/accounts">
                  Manage accounts
                </Link>
              </div>
              {accountLoading ? (
                <div className="employee-account-message" role="status">
                  <span className="spinner" />
                  Loading account details…
                </div>
              ) : accountError ? (
                <div
                  className="employee-account-message error-text"
                  role="alert"
                >
                  {accountError}
                </div>
              ) : account ? (
                <dl className="employee-info-grid">
                  <InfoField label="Account email" value={account.email} />
                  <InfoField label="Role" value={account.role} />
                  <InfoField
                    label="Account status"
                    value={account.enabled ? "Active" : "Disabled"}
                  />
                  <InfoField
                    label="Email"
                    value={<VerificationBadge channel="Email" verified={account.emailVerified} />}
                  />
                  <InfoField
                    label="Mobile"
                    value={<VerificationBadge channel="Mobile" verified={account.mobileVerified} />}
                  />
                  <InfoField
                    label="Last sign in"
                    value={
                      account.lastLoginAt
                        ? new Date(account.lastLoginAt).toLocaleString()
                        : "Never"
                    }
                  />
                </dl>
              ) : (
                <div className="employee-account-message">
                  No user account is linked to this employee. {employee.email ? (
                    <button className="button button-secondary" onClick={() => { setProvisioningRole("EMPLOYEE"); setProvisioningOpen(true); }}>Set up account</button>
                  ) : (
                    <span>Add an email address to the employee record before provisioning an account.</span>
                  )}
                </div>
              )}
            </section>
          ) : null}
        </div>
      </PageFrame>
      {formOpen && (
        <Modal
          title="Edit employee"
          onClose={() => {
            if (!saving) setFormOpen(false);
          }}
        >
          <EmployeeForm
            initialEmployee={employee}
            employees={employees}
            departments={departments}
            designations={designations}
            saving={saving}
            serverError={formError}
            serverFieldErrors={formFieldErrors}
            onClearServerError={() => { setFormError(""); setFormFieldErrors({}); }}
            onCancel={() => setFormOpen(false)}
            onSubmit={save}
          />
        </Modal>
      )}
      {provisioningOpen && employee && (
        <Modal title="Set up employee account" onClose={() => { if (!provisioningAccount) setProvisioningOpen(false); }}>
          <div className="employee-form">
            <p className="form-intro">This account will be linked directly to the selected employee record.</p>
            <dl className="employee-info-grid">
              <InfoField label="Employee" value={employee.name} />
              <InfoField label="Registered email" value={employee.email} />
              <label>Account role <span className="required-mark" aria-hidden="true">*</span><select value={provisioningRole} onChange={(event) => setProvisioningRole(event.target.value as UserRole)}><option value="EMPLOYEE">EMPLOYEE</option><option value="MANAGER">MANAGER</option><option value="HR">HR</option><option value="ADMIN">ADMIN</option></select></label>
            </dl>
            <div className="form-actions">
              <button type="button" className="button button-secondary" disabled={provisioningAccount} onClick={() => setProvisioningOpen(false)}>Cancel</button>
              <button type="button" className="button button-primary" disabled={provisioningAccount || !employee.email} onClick={() => void provisionEmployeeAccount()}>{provisioningAccount ? "Sending invitation…" : "Send setup invitation"}</button>
            </div>
          </div>
        </Modal>
      )}
      {toast && (
        <Toast
          message={toast.message}
          type={toast.type}
          onClose={() => setToast(null)}
        />
      )}
    </>
  );
}

function InfoSection({
  title,
  fields,
}: {
  title: string;
  fields: [string, string | null | undefined][];
}) {
  return (
    <section className="table-card employee-info-section">
      <div className="table-card-header">
        <div>
          <h2>{title}</h2>
        </div>
      </div>
      <dl className="employee-info-grid">
        {fields.map(([label, value]) => (
          <InfoField key={label} label={label} value={value} />
        ))}
      </dl>
    </section>
  );
}

function InfoField({
  label,
  value,
}: {
  label: string;
  value: ReactNode;
}) {
  return (
    <div>
      <dt>{label}</dt>
      <dd>{value || "—"}</dd>
    </div>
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

function formatEnum(value: string) {
  return value
    .toLowerCase()
    .split("_")
    .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
    .join(" ");
}
