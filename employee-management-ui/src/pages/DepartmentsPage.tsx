import { useCallback, useEffect, useState, type FormEvent } from "react";
import { Icon } from "../components/Icon";
import { Modal } from "../components/Modal";
import { Toast } from "../components/Toast";
import {
  createDepartment,
  deleteDepartment,
  getDepartments,
  updateDepartment,
} from "../services/departments";
import { getEmployees } from "../services/employees";
import type { Employee } from "../types/employee";
import type { Department, DepartmentInput } from "../types/modules";
import { getErrorMessage } from "../utils/errors";
import { PageFrame } from "./PageFrame";
import { useAuth } from "../contexts/AuthContext";
import { useConfirmation } from "../contexts/ConfirmationContext";
import { Pagination } from "../components/Pagination";
import { DEFAULT_PAGE_SIZE, getPageSlice } from "../utils/pagination";

export function DepartmentsPage() {
  const { user } = useAuth();
  const confirm = useConfirmation();
  const canManage = user?.role === "ADMIN" || user?.role === "HR";
  const [items, setItems] = useState<Department[]>([]);
  const [query, setQuery] = useState("");
  const [page, setPage] = useState(1);
  const [employees, setEmployees] = useState<Employee[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [editing, setEditing] = useState<Department | null>(null);
  const [open, setOpen] = useState(false);
  const [saving, setSaving] = useState(false);
  const [toast, setToast] = useState<{
    message: string;
    type: "success" | "error";
  } | null>(null);
  const refresh = useCallback(async () => {
    setLoading(true);
    try {
      const [depts, staff] = await Promise.all([
        getDepartments(),
        getEmployees(),
      ]);
      setItems(depts);
      setEmployees(staff);
      setError("");
    } catch (e) {
      setError(getErrorMessage(e, "Unable to load departments."));
    } finally {
      setLoading(false);
    }
  }, []);
  useEffect(() => {
    void refresh();
  }, [refresh]);
  const visibleItems = items.filter((item) =>
    `${item.name} ${item.description ?? ""} ${item.managerName ?? ""}`
      .toLowerCase()
      .includes(query.toLowerCase()),
  );
  const pageSlice = getPageSlice(visibleItems, page, DEFAULT_PAGE_SIZE);
  const save = async (input: DepartmentInput) => {
    setSaving(true);
    try {
      if (editing) await updateDepartment(editing.id, input);
      else await createDepartment(input);
      setOpen(false);
      setToast({
        message: editing ? "Department updated." : "Department created.",
        type: "success",
      });
      await refresh();
    } catch (e) {
      setToast({
        message: getErrorMessage(e, "Could not save department."),
        type: "error",
      });
    } finally {
      setSaving(false);
    }
  };
  const remove = async (item: Department) => {
    if (!(await confirm({ title: "Delete department", message: `Delete ${item.name}? Departments with employees cannot be deleted.`, confirmLabel: "Delete department", destructive: true }))) return;
    try {
      await deleteDepartment(item.id);
      setToast({ message: "Department deleted.", type: "success" });
      await refresh();
    } catch (e) {
      setToast({
        message: getErrorMessage(e, "Could not delete department."),
        type: "error",
      });
    }
  };
  return (
    <PageFrame
      eyebrow="ORGANIZATION"
      title="Departments"
      description={
        canManage
          ? "Organize teams and assign department managers."
          : "Review department information and team leads."
      }
      action={
        canManage && (
          <button
            className="button button-primary"
            onClick={() => {
              setEditing(null);
              setOpen(true);
            }}
          >
            <Icon name="plus" /> Add department
          </button>
        )
      }
    >
      <section className="table-card">
        <div className="table-card-header">
          <div>
            <h2>All departments</h2>
            <p>Employee distribution and department leads</p>
          </div>
          <span className="count-pill">
            {visibleItems.length} of {items.length} departments
          </span>
          <input
            className="module-search"
            aria-label="Search departments"
            placeholder="Search departments"
            value={query}
            onChange={(event) => {
              setQuery(event.target.value);
              setPage(1);
            }}
          />
        </div>
        {error ? (
          <div className="state-panel error-panel">
            <p>{error}</p>
            <button
              className="button button-secondary"
              onClick={() => void refresh()}
            >
              Try again
            </button>
          </div>
        ) : loading ? (
          <div className="state-panel">
            <div className="spinner" />
            <p>Loading departments…</p>
          </div>
        ) : visibleItems.length === 0 ? (
          <div className="state-panel empty-state">
            <h3>
              {items.length === 0
                ? "No departments"
                : "No matching departments"}
            </h3>
            <p>
              {items.length === 0
                ? "Create a department to assign employees to a team."
                : "Try another search."}
            </p>
          </div>
        ) : (
          <div className="table-scroll">
            <table>
              <thead>
                <tr>
                  <th>DEPARTMENT</th>
                  <th>DESCRIPTION</th>
                  <th>MANAGER</th>
                  <th>EMPLOYEES</th>
                  {canManage && <th>ACTIONS</th>}
                </tr>
              </thead>
              <tbody>
                {pageSlice.items.map((item) => (
                  <tr key={item.id}>
                    <td>
                      <strong>{item.name}</strong>
                    </td>
                    <td>{item.description || "—"}</td>
                    <td>{item.managerName || "—"}</td>
                    <td>
                      <span className="count-pill">{item.employeeCount}</span>
                    </td>
                    {canManage && (
                      <td>
                        <div className="row-actions">
                          <button
                            className="icon-button"
                            aria-label={`Edit ${item.name}`}
                            onClick={() => {
                              setEditing(item);
                              setOpen(true);
                            }}
                          >
                            <Icon name="edit" />
                          </button>
                          <button
                            className="icon-button danger-action"
                            aria-label={`Delete ${item.name}`}
                            onClick={() => void remove(item)}
                          >
                            <Icon name="trash" />
                          </button>
                        </div>
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        {!loading && !error && visibleItems.length > 0 && (
          <Pagination
            page={pageSlice.page}
            totalPages={pageSlice.totalPages}
            firstItem={pageSlice.firstItem}
            lastItem={pageSlice.lastItem}
            totalItems={visibleItems.length}
            itemLabel="departments"
            onPageChange={setPage}
          />
        )}
      </section>
      {open && (
        <Modal
          title={editing ? "Edit department" : "Add department"}
          onClose={() => setOpen(false)}
        >
          <DepartmentForm
            item={editing}
            employees={employees}
            saving={saving}
            onCancel={() => setOpen(false)}
            onSubmit={(input) => void save(input)}
          />
        </Modal>
      )}
      {toast && <Toast {...toast} onClose={() => setToast(null)} />}
    </PageFrame>
  );
}

function DepartmentForm({
  item,
  employees,
  saving,
  onCancel,
  onSubmit,
}: {
  item: Department | null;
  employees: Employee[];
  saving: boolean;
  onCancel: () => void;
  onSubmit: (input: DepartmentInput) => void;
}) {
  const [name, setName] = useState(item?.name ?? "");
  const [description, setDescription] = useState(item?.description ?? "");
  const [managerId, setManagerId] = useState(
    item?.managerId ? String(item.managerId) : "",
  );
  const submit = (event: FormEvent) => {
    event.preventDefault();
    if (!name.trim()) return;
    onSubmit({
      name: name.trim(),
      description: description.trim(),
      managerId: managerId ? Number(managerId) : null,
    });
  };
  return (
    <form className="employee-form" onSubmit={submit}>
      <p className="form-intro">Department details and manager assignment.</p>
      <label>
        Department name{" "}
        <span className="required-mark" aria-hidden="true">
          *
        </span>
        <input
          required
          autoFocus
          value={name}
          onChange={(e) => setName(e.target.value)}
        />
      </label>
      <label>
        Description
        <textarea
          rows={3}
          value={description}
          onChange={(e) => setDescription(e.target.value)}
        />
      </label>
      <label>
        Department manager
        <select
          value={managerId}
          onChange={(e) => setManagerId(e.target.value)}
        >
          <option value="">No manager assigned</option>
          {employees
            .filter((e) => e.employmentStatus === "ACTIVE")
            .map((e) => (
              <option value={e.id} key={e.id}>
                {e.name}
              </option>
            ))}
        </select>
      </label>
      <div className="form-actions">
        <button
          type="button"
          className="button button-secondary"
          onClick={onCancel}
          disabled={saving}
        >
          Cancel
        </button>
        <button className="button button-primary" disabled={saving}>
          {saving ? "Saving…" : "Save department"}
        </button>
      </div>
    </form>
  );
}
