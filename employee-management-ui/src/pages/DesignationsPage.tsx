import { useCallback, useEffect, useState, type FormEvent } from "react";
import { Icon } from "../components/Icon";
import { Modal } from "../components/Modal";
import { Toast } from "../components/Toast";
import {
  createDesignation,
  deleteDesignation,
  getDesignations,
  updateDesignation,
} from "../services/designations";
import { getDepartments } from "../services/departments";
import type {
  Department,
  Designation,
  DesignationInput,
} from "../types/modules";
import { getErrorMessage } from "../utils/errors";
import { PageFrame } from "./PageFrame";
import { useAuth } from "../contexts/AuthContext";
import { useConfirmation } from "../contexts/ConfirmationContext";
import { Pagination } from "../components/Pagination";
import { DEFAULT_PAGE_SIZE, getPageSlice } from "../utils/pagination";

export function DesignationsPage() {
  const { user } = useAuth();
  const confirm = useConfirmation();
  const canManage = user?.role === "ADMIN" || user?.role === "HR";
  const [items, setItems] = useState<Designation[]>([]);
  const [query, setQuery] = useState("");
  const [page, setPage] = useState(1);
  const [departments, setDepartments] = useState<Department[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [editing, setEditing] = useState<Designation | null>(null);
  const [open, setOpen] = useState(false);
  const [saving, setSaving] = useState(false);
  const [toast, setToast] = useState<{
    message: string;
    type: "success" | "error";
  } | null>(null);
  const refresh = useCallback(async () => {
    setLoading(true);
    try {
      const [roles, depts] = await Promise.all([
        getDesignations(),
        getDepartments(),
      ]);
      setItems(roles);
      setDepartments(depts);
      setError("");
    } catch (e) {
      setError(getErrorMessage(e, "Unable to load designations."));
    } finally {
      setLoading(false);
    }
  }, []);
  useEffect(() => {
    void refresh();
  }, [refresh]);
  const visibleItems = items.filter((item) =>
    `${item.name} ${item.description ?? ""} ${item.departmentName ?? ""}`
      .toLowerCase()
      .includes(query.toLowerCase()),
  );
  const pageSlice = getPageSlice(visibleItems, page, DEFAULT_PAGE_SIZE);
  const save = async (input: DesignationInput) => {
    setSaving(true);
    try {
      if (editing) await updateDesignation(editing.id, input);
      else await createDesignation(input);
      setOpen(false);
      setToast({
        message: editing ? "Designation updated." : "Designation created.",
        type: "success",
      });
      await refresh();
    } catch (e) {
      setToast({
        message: getErrorMessage(e, "Could not save designation."),
        type: "error",
      });
    } finally {
      setSaving(false);
    }
  };
  const remove = async (item: Designation) => {
    if (!(await confirm({ title: "Delete designation", message: `Delete ${item.name}? Assigned designations cannot be deleted.`, confirmLabel: "Delete designation", destructive: true }))) return;
    try {
      await deleteDesignation(item.id);
      setToast({ message: "Designation deleted.", type: "success" });
      await refresh();
    } catch (e) {
      setToast({
        message: getErrorMessage(e, "Could not delete designation."),
        type: "error",
      });
    }
  };
  return (
    <PageFrame
      eyebrow="ORGANIZATION"
      title="Designations"
      description={
        canManage
          ? "Manage employee titles and their department associations."
          : "Review designations and department associations."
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
            <Icon name="plus" /> Add designation
          </button>
        )
      }
    >
      <section className="table-card">
        <div className="table-card-header">
          <div>
            <h2>All designations</h2>
            <p>Roles can be associated with a department</p>
          </div>
          <span className="count-pill">
            {visibleItems.length} of {items.length} designations
          </span>
          <input
            className="module-search"
            aria-label="Search designations"
            placeholder="Search designations"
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
            <p>Loading designations…</p>
          </div>
        ) : visibleItems.length === 0 ? (
          <div className="state-panel empty-state">
            <h3>
              {items.length === 0
                ? "No designations"
                : "No matching designations"}
            </h3>
            <p>
              {items.length === 0
                ? "Create titles to assign them to employee records."
                : "Try another search."}
            </p>
          </div>
        ) : (
          <div className="table-scroll">
            <table>
              <thead>
                <tr>
                  <th>DESIGNATION</th>
                  <th>DEPARTMENT</th>
                  <th>EMPLOYEES</th>
                  {canManage && <th>ACTIONS</th>}
                </tr>
              </thead>
              <tbody>
                {pageSlice.items.map((item) => (
                  <tr key={item.id}>
                    <td>
                      <strong>{item.name}</strong>
                      <small className="employee-email">
                        {item.description || ""}
                      </small>
                    </td>
                    <td>{item.departmentName || "Any department"}</td>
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
            itemLabel="designations"
            onPageChange={setPage}
          />
        )}
      </section>
      {open && (
        <Modal
          title={editing ? "Edit designation" : "Add designation"}
          onClose={() => setOpen(false)}
        >
          <DesignationForm
            item={editing}
            departments={departments}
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

function DesignationForm({
  item,
  departments,
  saving,
  onCancel,
  onSubmit,
}: {
  item: Designation | null;
  departments: Department[];
  saving: boolean;
  onCancel: () => void;
  onSubmit: (input: DesignationInput) => void;
}) {
  const [name, setName] = useState(item?.name ?? "");
  const [description, setDescription] = useState(item?.description ?? "");
  const [departmentId, setDepartmentId] = useState(
    item?.departmentId ? String(item.departmentId) : "",
  );
  const submit = (event: FormEvent) => {
    event.preventDefault();
    if (!name.trim()) return;
    onSubmit({
      name: name.trim(),
      description: description.trim(),
      departmentId: departmentId ? Number(departmentId) : null,
    });
  };
  return (
    <form className="employee-form" onSubmit={submit}>
      <p className="form-intro">
        Set a designation title and optional department.
      </p>
      <label>
        Designation name{" "}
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
        Department
        <select
          value={departmentId}
          onChange={(e) => setDepartmentId(e.target.value)}
        >
          <option value="">Available to all departments</option>
          {departments.map((d) => (
            <option key={d.id} value={d.id}>
              {d.name}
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
          {saving ? "Saving…" : "Save designation"}
        </button>
      </div>
    </form>
  );
}
