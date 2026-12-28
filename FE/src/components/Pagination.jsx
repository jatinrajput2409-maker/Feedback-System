export default function Pagination({ page, totalPages, totalElements, onChange }) {
  if (totalElements === null || totalElements === undefined) return null
  if (!totalPages || totalPages <= 1) {
    return (
      <div className="pagination">
        <span>
          {totalElements} result{totalElements === 1 ? '' : 's'}
        </span>
      </div>
    )
  }

  const windowSize = 5
  const start = Math.max(0, Math.min(page - 2, totalPages - windowSize))
  const end = Math.min(totalPages, start + windowSize)
  const pages = []
  for (let index = start; index < end; index += 1) pages.push(index)

  return (
    <div className="pagination">
      <span>
        {totalElements} result{totalElements === 1 ? '' : 's'} · page {page + 1} of {totalPages}
      </span>
      <div className="pagination-controls">
        <button type="button" disabled={page <= 0} onClick={() => onChange(page - 1)}>
          Prev
        </button>
        {pages.map((pageNumber) => (
          <button
            type="button"
            key={pageNumber}
            className={pageNumber === page ? 'active' : ''}
            onClick={() => onChange(pageNumber)}
          >
            {pageNumber + 1}
          </button>
        ))}
        <button type="button" disabled={page >= totalPages - 1} onClick={() => onChange(page + 1)}>
          Next
        </button>
      </div>
    </div>
  )
}
