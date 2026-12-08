import type { Employee } from "../types/employee";

export function filterEmployees(
  employees: Employee[],
  search: string,
  department: string,
): Employee[] {
  const normalizedSearch = search.trim().toLocaleLowerCase();

  return employees.filter((employee) => {
    const searchable = [
      employee.name,
      employee.email ?? "",
      String(employee.id),
    ]
      .join(" ")
      .toLocaleLowerCase();
    const matchesSearch =
      normalizedSearch === "" || searchable.includes(normalizedSearch);
    const matchesDepartment =
      department === "all" || employee.department === department;
    return matchesSearch && matchesDepartment;
  });
}

export function paginateEmployees<T>(
  items: T[],
  requestedPage: number,
  pageSize: number,
) {
  const totalItems = items.length;
  const totalPages = Math.max(1, Math.ceil(totalItems / pageSize));
  const currentPage = Math.min(Math.max(1, requestedPage), totalPages);
  const startIndex = (currentPage - 1) * pageSize;

  return {
    items: items.slice(startIndex, startIndex + pageSize),
    currentPage,
    totalPages,
    totalItems,
    firstItem: totalItems === 0 ? 0 : startIndex + 1,
    lastItem: Math.min(startIndex + pageSize, totalItems),
  };
}
