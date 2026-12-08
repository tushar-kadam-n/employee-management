interface PaginationProps {
  page: number;
  totalPages: number;
  firstItem: number;
  lastItem: number;
  totalItems: number;
  itemLabel: string;
  onPageChange: (page: number) => void;
}

export function Pagination({
  page,
  totalPages,
  firstItem,
  lastItem,
  totalItems,
  itemLabel,
  onPageChange,
}: PaginationProps) {
  if (totalItems === 0) return null;
  return (
    <nav className="pagination-bar" aria-label={`${itemLabel} pagination`}>
      <p className="pagination-summary" aria-live="polite">
        Showing {firstItem}–{lastItem} of {totalItems} {itemLabel}
      </p>
      <div className="pagination-controls">
        <button
          type="button"
          className="pagination-button"
          disabled={page <= 1}
          onClick={() => onPageChange(page - 1)}
        >
          Previous
        </button>
        <span className="page-indicator" aria-current="page">
          Page {page} of {totalPages}
        </span>
        <button
          type="button"
          className="pagination-button"
          disabled={page >= totalPages}
          onClick={() => onPageChange(page + 1)}
        >
          Next
        </button>
      </div>
    </nav>
  );
}
