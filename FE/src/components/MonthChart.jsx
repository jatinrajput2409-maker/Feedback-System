import { formatMonth } from '../lib/format'

function monthParts(month) {
  const [year, monthNumber] = (month || '').split('-').map(Number)
  if (!year || !monthNumber) return { mon: month || '', yr: '' }
  return {
    mon: new Date(year, monthNumber - 1, 1).toLocaleString('en-US', { month: 'short' }),
    yr: String(year).slice(-2),
  }
}

export default function MonthChart({ trends = [] }) {
  if (!trends.length) {
    return <div className="empty">No trend data yet.</div>
  }
  const max = Math.max(1, ...trends.map((item) => item.responses || 0))
  return (
    <div className="month-chart" role="img" aria-label="Monthly feedback responses">
      {trends.map((trend) => {
        const { mon, yr } = monthParts(trend.month)
        return (
          <div
            className="month-col"
            key={trend.month}
            title={`${formatMonth(trend.month)}: ${trend.responses} response${trend.responses === 1 ? '' : 's'}`}
          >
            <span className="month-value">{trend.responses > 0 ? trend.responses : ''}</span>
            <div className="month-bar" style={{ height: `${Math.max((trend.responses / max) * 100, 2)}%` }} />
            <span className="month-label">
              {mon}
              <small>{yr}</small>
            </span>
          </div>
        )
      })}
    </div>
  )
}
