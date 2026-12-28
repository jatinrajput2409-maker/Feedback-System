export default function RatingBars({ distribution = [] }) {
  if (!distribution.length) {
    return <div className="empty">No rating data yet.</div>
  }
  const max = Math.max(1, ...distribution.map((item) => item.count || 0))
  return (
    <div className="bars">
      {distribution.map((item) => (
        <div className="bar-row" key={item.rating}>
          <span className="bar-label">
            {item.rating} star{item.rating === 1 ? '' : 's'}
          </span>
          <div className="bar-track">
            <div className="bar-fill" style={{ width: `${((item.count || 0) / max) * 100}%` }} />
          </div>
          <span className="bar-count">{item.count || 0}</span>
        </div>
      ))}
    </div>
  )
}
