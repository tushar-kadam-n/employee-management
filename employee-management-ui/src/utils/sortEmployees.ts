import type { Employee } from "../types/employee";
import type { SortDirection } from "../components/SortableHeader";

export type EmployeeSortKey =
  | "name"
  | "id"
  | "email"
  | "department"
  | "designation"
  | "employmentStatus"
  | "dateOfJoining";

type SortValue = string | number | null | undefined;

function valueFor(employee: Employee, key: EmployeeSortKey): SortValue {
  return employee[key];
}

export function sortEmployees(
  employees: Employee[],
  key: EmployeeSortKey,
  direction: SortDirection,
): Employee[] {
  const factor = direction === "asc" ? 1 : -1;
  return employees
    .map((employee, index) => ({
      employee,
      index,
      value: valueFor(employee, key),
    }))
    .sort((left, right) => {
      const leftMissing = left.value == null || left.value === "";
      const rightMissing = right.value == null || right.value === "";
      if (leftMissing !== rightMissing) return leftMissing ? 1 : -1;
      if (leftMissing) return left.index - right.index;

      let comparison: number;
      if (typeof left.value === "number" && typeof right.value === "number") {
        comparison = left.value - right.value;
      } else {
        comparison = String(left.value).localeCompare(
          String(right.value),
          undefined,
          {
            sensitivity: "base",
            numeric: true,
          },
        );
      }
      return comparison === 0 ? left.index - right.index : comparison * factor;
    })
    .map(({ employee }) => employee);
}
