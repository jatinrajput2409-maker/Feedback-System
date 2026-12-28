const TONES = {
  ACTIVE: 'ok',
  PUBLISHED: 'ok',
  INACTIVE: 'muted',
  DRAFT: 'muted',
  CLOSED: 'warn',
  ARCHIVED: 'dark',
}

export default function StatusBadge({ status }) {
  if (!status) return <span>—</span>
  return <span className={`status status-${TONES[status] || 'muted'}`}>{status}</span>
}
