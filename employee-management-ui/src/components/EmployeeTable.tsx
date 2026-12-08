import { useEffect, useMemo, useState } from "react";
import { Icon } from "./Icon";
import type { Employee } from "../types/employee";
import { filterEmployees, paginateEmployees } from "../utils/filterEmployees";
import { Link } from "react-router-dom";
import type { Department, Designation } from "../types/modules";
import { Pagination } from "./Pagination";
import { SearchInput } from "./SearchInput";
import { SortableHeader, type SortDirection } from "./SortableHeader";
import { sortEmployees, type EmployeeSortKey } from "../utils/sortEmployees";

interface Props {
  employees: Employee[];
  departments: Department[];
  designations: Designation[];
  loading: boolean;
  canManage: boolean;
  onEdit: (employee: Employee) => void;
  onDelete: (employee: Employee) => void;
  onStatusChange: (employee: Employee) => void;
}

const pageSize = 10;

export function EmployeeTable({
  employees,
  departments: departmentCatalog,
  designations: designationCatalog,
  loading,
  canManage,
  onEdit,
  onDelete,
  onStatusChange,
}: Props) {
  const [search, setSearch] = useState("");
  const [department, setDepartment] = useState("all");
  const [designation, setDesignation] = useState("all");
  const [status, setStatus] = useState("all");
  const [sortKey, setSortKey] = useState<EmployeeSortKey | null>(null);
  const [sortDirection, setSortDirection] = useState<SortDirection>("asc");
  const [page, setPage] = useState(1);
  const departments = useMemo(() => {
    const names = departmentCatalog.length
      ? departmentCatalog.map((item) => item.name)
      : employees.map((item) => item.department);
    return [...new Set(names)].sort((a, b) => a.localeCompare(b));
  }, [departmentCatalog, employees]);
  const designations = useMemo(() => {
    const names = designationCatalog.length
      ? designationCatalog.map((item) => item.name)
      : employees
          .map((item) => item.designation)
          .filter((value): value is string => Boolean(value));
    return [...new Set(names)].sort((a, b) => a.localeCompare(b));
  }, [designationCatalog, employees]);
  const changeSort = (nextKey: EmployeeSortKey) => {
    if (nextKey === sortKey) {
      setSortDirection((current) =>
        current === "asc" ? "desc" : "asc",
      );
    } else {
      setSortKey(nextKey);
      setSortDirection("asc");
    }
    setPage(1);
  };

  const filteredEmployees = useMemo(() => {
    const filtered = filterEmployees(employees, search, department).filter(
      (employee) =>
        (designation === "all" || employee.designation === designation) &&
        (status === "all" || employee.employmentStatus === status),
    );
    return sortEmployees(filtered, sortKey ?? "name", sortDirection);
  }, [
    employees,
    search,
    department,
    designation,
    status,
    sortKey,
    sortDirection,
  ]);
  const pagination = useMemo(
    () => paginateEmployees(filteredEmployees, page, pageSize),
    [filteredEmployees, page],
  );

  useEffect(() => {
    if (department !== "all" && !departments.includes(department)) {
      setDepartment("all");
      setPage(1);
    }
  }, [department, departments]);

  useEffect(() => {
    if (designation !== "all" && !designations.includes(designation)) {
      setDesignation("all");
      setPage(1);
    }
  }, [designation, designations]);

  useEffect(() => {
    if (page !== pagination.currentPage) setPage(pagination.currentPage);
  }, [page, pagination.currentPage]);

  if (loading)
    return (
      <div className="state-panel">
        <div className="spinner" />
        <p>Loading employees…</p>
      </div>
    );
  const hasFilters =
    search.trim().length > 0 ||
    department !== "all" ||
    designation !== "all" ||
    status !== "all";
  return (
    <>
      <div className="employee-filters" aria-label="Employee directory filters">
        <SearchInput
          label="Search by employee name, email or ID"
          placeholder="Search name, email or ID…"
          value={search}
          onChange={(value) => {
            setSearch(value);
            setPage(1);
          }}
        />
        <label className="department-control">
          <span className="sr-only">Filter by department</span>
          <select
            value={department}
            onChange={(event) => {
              setDepartment(event.target.value);
              setPage(1);
            }}
          >
            <option value="all">All Departments</option>
            {departments.map((item) => (
              <option key={item} value={item}>
                {item}
              </option>
            ))}
          </select>
        </label>
        <label className="department-control">
          <span className="sr-only">Filter by designation</span>
          <select
            value={designation}
            onChange={(event) => {
              setDesignation(event.target.value);
              setPage(1);
            }}
          >
            <option value="all">All Designations</option>
            {designations.map((item) => (
              <option key={item}>{item}</option>
            ))}
          </select>
        </label>
        <label className="department-control">
          <span className="sr-only">Filter by employment status</span>
          <select
            value={status}
            onChange={(event) => {
              setStatus(event.target.value);
              setPage(1);
            }}
          >
            <option value="all">All Statuses</option>
            <option value="ACTIVE">Active</option>
            <option value="INACTIVE">Inactive</option>
          </select>
        </label>
      </div>
      {employees.length === 0 ? (
        <div className="state-panel empty-state">
          <span className="state-icon">
            <Icon name="users" />
          </span>
          <h3>
            {canManage ? "No employees yet" : "No employees in your team"}
          </h3>
          <p>
            {canManage
              ? "Add your first employee to start building the directory."
              : "Employee records for your team will appear here."}
          </p>
        </div>
      ) : filteredEmployees.length === 0 ? (
        <div className="state-panel empty-state">
          <span className="state-icon">
            <Icon name="search" />
          </span>
          <h3>No matching employees</h3>
          <p>Adjust your search or filters and try again.</p>
          {hasFilters && (
            <button
              className="button button-secondary clear-filters"
              onClick={() => {
                setSearch("");
                setDepartment("all");
                setDesignation("all");
                setStatus("all");
                setPage(1);
              }}
            >
              Clear filters
            </button>
          )}
        </div>
      ) : (
        <div className="table-scroll">
          <table className="employee-table">
            <thead>
              <tr>
                <SortableHeader
                  label="Employee name"
                  sortKey="name"
                  activeKey={sortKey}
                  direction={sortDirection}
                  onSort={changeSort}
                />
                <SortableHeader
                  label="Employee ID"
                  sortKey="id"
                  activeKey={sortKey}
                  direction={sortDirection}
                  onSort={changeSort}
                />
                <SortableHeader
                  label="Email"
                  sortKey="email"
                  activeKey={sortKey}
                  direction={sortDirection}
                  onSort={changeSort}
                />
                <SortableHeader
                  label="Department"
                  sortKey="department"
                  activeKey={sortKey}
                  direction={sortDirection}
                  onSort={changeSort}
                />
                <SortableHeader
                  label="Designation"
                  sortKey="designation"
                  activeKey={sortKey}
                  direction={sortDirection}
                  onSort={changeSort}
                />
                <SortableHeader
                  label="Employment status"
                  sortKey="employmentStatus"
                  activeKey={sortKey}
                  direction={sortDirection}
                  onSort={changeSort}
                />
                <SortableHeader
                  label="Joining date"
                  sortKey="dateOfJoining"
                  activeKey={sortKey}
                  direction={sortDirection}
                  onSort={changeSort}
                />
                {canManage && (
                  <th>
                    <span className="sr-only">Actions</span>
                  </th>
                )}
              </tr>
            </thead>
            <tbody>
              {pagination.items.map((employee, index) => (
                <tr key={employee.id}>
                  <td className="employee-name-cell" data-label="Employee name">
                    <div className="employee-cell">
                      <span
                        className={`avatar employee-avatar avatar-color-${index % 5}`}
                      >
                        {employee.name
                          .trim()
                          .split(/\s+/)
                          .slice(0, 2)
                          .map((part) => part[0]?.toUpperCase())
                          .join("")}
                      </span>
                      <span>
                        <Link
                          className="employee-name employee-name-link"
                          to={`/employees/${employee.id}`}
                        >
                          {employee.name}
                        </Link>
                      </span>
                    </div>
                  </td>
                  <td
                    className="employee-data-cell employee-id-cell"
                    data-label="Employee ID"
                  >
                    {employee.id}
                  </td>
                  <td
                    className="employee-data-cell employee-email-cell"
                    data-label="Email"
                  >
                    {employee.email || "—"}
                  </td>
                  <td className="employee-data-cell" data-label="Department">
                    <span className="department-tag">
                      {employee.department}
                    </span>
                  </td>
                  <td className="employee-data-cell" data-label="Designation">
                    {employee.designation || "—"}
                  </td>
                  <td className="employee-data-cell" data-label="Employment status">
                    <span
                      className={`status-pill status-${employee.employmentStatus.toLowerCase()}`}
                    >
                      {employee.employmentStatus === "ACTIVE"
                        ? "Active"
                        : "Inactive"}
                    </span>
                  </td>
                  <td className="employee-data-cell" data-label="Joining date">
                    {employee.dateOfJoining || "—"}
                  </td>
                  {canManage && (
                    <td className="employee-actions-cell" data-label="Actions">
                      <div className="row-actions">
                        <button
                          className="icon-button"
                          aria-label={`Edit ${employee.name}`}
                          title="Edit employee"
                          onClick={() => onEdit(employee)}
                        >
                          <Icon name="edit" />
                        </button>
                        <button
                          className="icon-button"
                          aria-label={`${employee.employmentStatus === "ACTIVE" ? "Deactivate" : "Activate"} ${employee.name}`}
                          title={
                            employee.employmentStatus === "ACTIVE"
                              ? "Deactivate"
                              : "Activate"
                          }
                          onClick={() => onStatusChange(employee)}
                        >
                          <Icon
                            name={
                              employee.employmentStatus === "ACTIVE"
                                ? "pause"
                                : "play"
                            }
                          />
                        </button>
                        <button
                          className="icon-button danger-action"
                          aria-label={`Delete ${employee.name}`}
                          title="Delete employee"
                          onClick={() => onDelete(employee)}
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
      {filteredEmployees.length > 0 && (
        <Pagination
          page={pagination.currentPage}
          totalPages={pagination.totalPages}
          firstItem={pagination.firstItem}
          lastItem={pagination.lastItem}
          totalItems={pagination.totalItems}
          itemLabel="employees"
          onPageChange={setPage}
        />
      )}
    </>
  );
}
