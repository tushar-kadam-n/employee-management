import { useRef, useState, type FormEvent } from "react";
import { EmailField } from "./EmailField";
import { emailValidationError } from "../utils/email";
import type { Employee, EmployeeInput } from "../types/employee";
import type { Department, Designation } from "../types/modules";

interface Props {
  initialEmployee: Employee | null;
  employees: Employee[];
  departments: Department[];
  designations: Designation[];
  saving: boolean;
  serverError?: string;
  serverFieldErrors?: Record<string, string>;
  onClearServerError?: () => void;
  onCancel: () => void;
  onSubmit: (input: EmployeeInput) => Promise<void>;
}

type FormField = "firstName" | "department";

export function EmployeeForm({
  initialEmployee,
  employees,
  departments,
  designations,
  saving,
  serverError,
  serverFieldErrors = {},
  onClearServerError,
  onCancel,
  onSubmit,
}: Props) {
  const [values, setValues] = useState<EmployeeInput>({
    name: initialEmployee?.name ?? "",
    firstName: initialEmployee?.firstName ?? "",
    lastName: initialEmployee?.lastName ?? "",
    email: initialEmployee?.email ?? "",
    phoneNumber: initialEmployee?.phoneNumber ?? "",
    dateOfBirth: initialEmployee?.dateOfBirth ?? "",
    gender: initialEmployee?.gender ?? "",
    dateOfJoining:
      initialEmployee?.dateOfJoining ?? new Date().toISOString().slice(0, 10),
    department: initialEmployee?.department ?? "",
    departmentId: initialEmployee?.departmentId ?? null,
    designation: initialEmployee?.designation ?? "",
    designationId: initialEmployee?.designationId ?? null,
    employmentType: initialEmployee?.employmentType ?? "FULL_TIME",
    employmentStatus: initialEmployee?.employmentStatus ?? "ACTIVE",
    reportingManagerId: initialEmployee?.reportingManagerId ?? null,
    address: initialEmployee?.address ?? "",
  });
  const [fieldErrors, setFieldErrors] = useState<
    Partial<Record<FormField, string>>
  >({});
  const [submitted, setSubmitted] = useState(false);
  const submitLocked = useRef(false);

  const change = <K extends keyof EmployeeInput>(
    key: K,
    value: EmployeeInput[K],
  ) => {
    setValues((current) => ({ ...current, [key]: value }));
    setFieldErrors((current) => ({
      ...current,
      [key === "departmentId" ? "department" : key]: undefined,
    }));
  };

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (saving || submitLocked.current) return;
    setSubmitted(true);
    onClearServerError?.();
    const firstName = values.firstName?.trim() ?? "";
    const lastName = values.lastName?.trim() ?? "";
    const name = [firstName, lastName].filter(Boolean).join(" ");
    const nextErrors: Partial<Record<FormField, string>> = {};
    if (!firstName) nextErrors.firstName = "First name is required.";
    if (!values.department?.trim())
      nextErrors.department = "Select a department.";
    const emailError = emailValidationError(values.email ?? "", false);
    setFieldErrors(nextErrors);
    if (Object.keys(nextErrors).length || emailError) return;
    submitLocked.current = true;
    try {
      await onSubmit({
        ...values,
        name,
        firstName,
        lastName,
        email: values.email?.trim().toLowerCase(),
      });
    } finally {
      submitLocked.current = false;
    }
  };

  const changeDepartment = (id: string) => {
    const department = departments.find((item) => String(item.id) === id);
    const designationStillValid =
      !values.designationId ||
      designations.some(
        (item) =>
          item.id === values.designationId &&
          (!item.departmentId || item.departmentId === department?.id),
      );
    setValues((current) => ({
      ...current,
      departmentId: department?.id ?? null,
      department: department?.name ?? "",
      ...(designationStillValid
        ? {}
        : { designationId: null, designation: "" }),
    }));
    setFieldErrors((current) => ({ ...current, department: undefined }));
  };

  const departmentDesignations = designations.filter(
    (item) => !item.departmentId || item.departmentId === values.departmentId,
  );
  const inactiveAssignedManager = employees.find(
    (item) => item.id === values.reportingManagerId && item.employmentStatus !== "ACTIVE",
  );
  const managerUnavailable = initialEmployee?.reportingManagerId === values.reportingManagerId
    && values.reportingManagerId !== null
    && !employees.some((item) => item.id === values.reportingManagerId);
  const reportingManagerError = serverFieldErrors.reportingManagerId;

  return (
    <form
      className="employee-form full-form employee-editor"
      noValidate
      aria-busy={saving}
      onChange={() => onClearServerError?.()}
      onSubmit={submit}
    >
      <p className="form-intro">
        {initialEmployee
          ? "Update this employee’s information."
          : "Create an employee record."}{" "}
        Fields marked <span className="required-mark">*</span> are required.
      </p>

      <fieldset className="employee-form-section">
        <legend>Personal information</legend>
        <div className="form-grid">
          <label>
            First name <span className="required-mark">*</span>
            <input
              required
              maxLength={80}
              autoComplete="given-name"
              autoFocus={!initialEmployee}
              value={values.firstName}
              aria-invalid={Boolean(fieldErrors.firstName)}
              aria-describedby={
                fieldErrors.firstName ? "employee-first-name-error" : undefined
              }
              onChange={(event) => change("firstName", event.target.value)}
            />
            {fieldErrors.firstName && (
              <small className="field-error" id="employee-first-name-error">
                {fieldErrors.firstName}
              </small>
            )}
          </label>
          <label>
            Last name
            <input
              maxLength={80}
              autoComplete="family-name"
              value={values.lastName}
              onChange={(event) => change("lastName", event.target.value)}
            />
          </label>
          <label>
            Date of birth
            <input
              type="date"
              value={values.dateOfBirth ?? ""}
              onChange={(event) => change("dateOfBirth", event.target.value)}
            />
          </label>
          <label>
            Gender
            <select
              value={values.gender ?? ""}
              onChange={(event) => change("gender", event.target.value)}
            >
              <option value="">Select gender</option>
              <option>Female</option>
              <option>Male</option>
              <option>Non-binary</option>
              <option>Prefer not to say</option>
            </select>
          </label>
        </div>
      </fieldset>

      <fieldset className="employee-form-section">
        <legend>Contact information</legend>
        <div className="form-grid">
          <div className="employee-form-field">
            <EmailField
              value={values.email ?? ""}
              submitted={submitted}
              onChange={(value) => change("email", value)}
            />
          </div>
          <label>
            Phone
            <input
              type="tel"
              maxLength={40}
              autoComplete="tel"
              value={values.phoneNumber ?? ""}
              onChange={(event) => change("phoneNumber", event.target.value)}
            />
          </label>
          <label className="form-span">
            Address
            <textarea
              rows={2}
              maxLength={2000}
              autoComplete="street-address"
              value={values.address ?? ""}
              onChange={(event) => change("address", event.target.value)}
            />
            <small className="field-hint">Maximum 2,000 characters.</small>
          </label>
        </div>
      </fieldset>

      <fieldset className="employee-form-section">
        <legend>Employment information</legend>
        <div className="form-grid">
          <label>
            Date joined
            <input
              type="date"
              value={values.dateOfJoining ?? ""}
              onChange={(event) => change("dateOfJoining", event.target.value)}
            />
          </label>
          <label>
            Department <span className="required-mark">*</span>
            <select
              required
              value={values.departmentId ?? ""}
              aria-invalid={Boolean(fieldErrors.department)}
              aria-describedby={
                fieldErrors.department ? "employee-department-error" : undefined
              }
              onChange={(event) => changeDepartment(event.target.value)}
            >
              <option value="">Select department</option>
              {departments.map((item) => (
                <option key={item.id} value={item.id}>
                  {item.name}
                </option>
              ))}
            </select>
            {fieldErrors.department && (
              <small className="field-error" id="employee-department-error">
                {fieldErrors.department}
              </small>
            )}
          </label>
          <label>
            Designation
            <select
              value={values.designationId ?? ""}
              onChange={(event) => {
                const item = departmentDesignations.find(
                  (designation) =>
                    String(designation.id) === event.target.value,
                );
                change("designationId", item?.id ?? null);
                change("designation", item?.name ?? "");
              }}
            >
              <option value="">Select designation</option>
              {departmentDesignations.map((item) => (
                <option key={item.id} value={item.id}>
                  {item.name}
                </option>
              ))}
            </select>
          </label>
          <label>
            Employment type
            <select
              value={values.employmentType}
              onChange={(event) =>
                change(
                  "employmentType",
                  event.target.value as EmployeeInput["employmentType"],
                )
              }
            >
              <option value="FULL_TIME">Full-time</option>
              <option value="PART_TIME">Part-time</option>
              <option value="CONTRACT">Contract</option>
            </select>
          </label>
          <label>
            Employment status
            <select
              value={values.employmentStatus}
              onChange={(event) =>
                change(
                  "employmentStatus",
                  event.target.value as EmployeeInput["employmentStatus"],
                )
              }
            >
              <option value="ACTIVE">Active</option>
              <option value="INACTIVE">Inactive</option>
            </select>
          </label>
          <label>
            Reporting manager
            <select
              value={values.reportingManagerId ?? ""}
              aria-invalid={Boolean(reportingManagerError)}
              aria-describedby={reportingManagerError ? "employee-manager-error" : undefined}
              onChange={(event) =>
                change(
                  "reportingManagerId",
                  event.target.value ? Number(event.target.value) : null,
                )
              }
            >
              <option value="">No manager</option>
              {inactiveAssignedManager && (
                <option value={inactiveAssignedManager.id} disabled>
                  {inactiveAssignedManager.name} (inactive — current assignment)
                </option>
              )}
              {managerUnavailable && values.reportingManagerId !== null && (
                <option value={values.reportingManagerId} disabled>
                  Current manager unavailable (#{values.reportingManagerId})
                </option>
              )}
              {employees
                .filter(
                  (item) =>
                    item.id !== initialEmployee?.id &&
                    item.employmentStatus === "ACTIVE",
                )
                .map((item) => (
                  <option key={item.id} value={item.id}>
                    {item.name}
                  </option>
                ))}
            </select>
            {inactiveAssignedManager && (
              <small className="field-hint">This existing manager is inactive. The relationship will be kept unless you change it or select no manager.</small>
            )}
            {managerUnavailable && (
              <small className="field-hint">The current manager is unavailable. Choose an active manager or select no manager to clear the relationship.</small>
            )}
            {reportingManagerError && (
              <small className="field-error" id="employee-manager-error">{reportingManagerError}</small>
            )}
          </label>
        </div>
      </fieldset>

      {serverError && (
        <div className="employee-form-server-error" role="alert">
          {serverError}
        </div>
      )}
      <div className="form-actions">
        <button
          className="button button-secondary"
          type="button"
          onClick={onCancel}
          disabled={saving}
        >
          Cancel
        </button>
        <button
          className="button button-primary"
          type="submit"
          disabled={saving}
        >
          {saving
            ? "Saving…"
            : initialEmployee
              ? "Save changes"
              : "Add employee"}
        </button>
      </div>
    </form>
  );
}
