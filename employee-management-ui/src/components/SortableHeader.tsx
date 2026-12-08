export type SortDirection = "asc" | "desc";

interface SortableHeaderProps<Key extends string> {
  label: string;
  sortKey: Key;
  activeKey: Key | null;
  direction: SortDirection;
  onSort: (key: Key) => void;
}

export function SortableHeader<Key extends string>({
  label,
  sortKey,
  activeKey,
  direction,
  onSort,
}: SortableHeaderProps<Key>) {
  const active = activeKey === sortKey;
  return (
    <th
      aria-sort={
        active ? (direction === "asc" ? "ascending" : "descending") : "none"
      }
    >
      <button
        type="button"
        className={`sortable-header${active ? " is-active" : ""}`}
        onClick={() => onSort(sortKey)}
        aria-label={`Sort by ${label}${active ? `, currently ${direction === "asc" ? "ascending" : "descending"}` : ""}`}
      >
        <span>{label}</span>
        <span className="sort-indicator" aria-hidden="true">
          {active ? (direction === "asc" ? "↑" : "↓") : "↕"}
        </span>
      </button>
    </th>
  );
}
