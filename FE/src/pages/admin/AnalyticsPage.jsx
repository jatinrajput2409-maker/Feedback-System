import { useEffect, useState } from 'react'
import Alert from '../../components/Alert'
import Loading from '../../components/Loading'
import MonthChart from '../../components/MonthChart'
import RatingBars from '../../components/RatingBars'
import StatusBadge from '../../components/StatusBadge'
import { adminApi } from '../../lib/api'
import { errorMessage, formatDateTime, formatRating } from '../../lib/format'

export default function AnalyticsPage() {
  const [forms, setForms] = useState([])
  const [formId, setFormId] = useState('')
  const [summary, setSummary] = useState(null)
  const [performance, setPerformance] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    let active = true
    adminApi
      .forms({ size: 100, sort: 'createdAt', direction: 'desc' })
      .then((data) => {
        if (active) setForms(data?.content || [])
      })
      .catch(() => {})
    adminApi
      .formPerformance()
      .then((data) => {
        if (active) setPerformance(data || [])
      })
      .catch(() => {})
    return () => {
      active = false
    }
  }, [])

  useEffect(() => {
    let active = true

    async function load() {
      setLoading(true)
      setError('')
      try {
        const data = await adminApi.feedbackSummary({ formId: formId || undefined })
        if (active) setSummary(data)
      } catch (err) {
        if (active) setError(errorMessage(err))
      } finally {
        if (active) setLoading(false)
      }
    }

    load()
    return () => {
      active = false
    }
  }, [formId])

  return (
    <div>
      <div className="page-head">
        <div>
          <h1>Analytics</h1>
          <p className="page-sub">Response totals, rating distribution, monthly trends and per-form performance.</p>
        </div>
      </div>

      <Alert type="error">{error}</Alert>

      <div className="toolbar">
        <label className="filter-field wide">
          Feedback form
          <select className="control" value={formId} onChange={(event) => setFormId(event.target.value)}>
            <option value="">All forms</option>
            {forms.map((item) => (
              <option key={item.id} value={item.id}>
                {item.title}
              </option>
            ))}
          </select>
        </label>
      </div>

      {loading && !summary ? (
        <div className="card">
          <Loading />
        </div>
      ) : null}

      {summary ? (
        <div className="stack">
          <div className="grid-stats">
            <div className="stat">
              <span className="stat-label">Forms</span>
              <span className="stat-value accent">{summary.totalForms}</span>
              <span className="stat-sub">{summary.publishedForms} published</span>
            </div>
            <div className="stat">
              <span className="stat-label">Total responses</span>
              <span className="stat-value accent">{summary.totalResponses}</span>
              <span className="stat-sub">All submissions stored</span>
            </div>
            <div className="stat">
              <span className="stat-label">Average rating</span>
              <span className="stat-value">{formatRating(summary.averageRating)}</span>
              <span className="stat-sub">Out of 5</span>
            </div>
            <div className="stat">
              <span className="stat-label">Anonymous</span>
              <span className="stat-value">{summary.anonymousResponses}</span>
              <span className="stat-sub">No name or email given</span>
            </div>
            <div className="stat">
              <span className="stat-label">Identified</span>
              <span className="stat-value">{summary.identifiedResponses}</span>
              <span className="stat-sub">With name or email</span>
            </div>
          </div>

          <div className="grid-2 equal">
            <section className="card">
              <div className="card-head">
                <div>
                  <h2 className="card-title">Rating distribution</h2>
                  <p className="card-sub">Normalized to a 1–5 scale for all rating questions.</p>
                </div>
              </div>
              <RatingBars distribution={summary.ratingDistribution || []} />
            </section>

            <section className="card">
              <div className="card-head">
                <div>
                  <h2 className="card-title">Monthly trend</h2>
                  <p className="card-sub">Responses per month for the last 12 months.</p>
                </div>
              </div>
              <MonthChart trends={summary.monthlyTrends || []} />
            </section>
          </div>
        </div>
      ) : null}

      <section className="card" style={{ marginTop: 16 }}>
        <div className="card-head">
          <div>
            <h2 className="card-title">Form performance</h2>
            <p className="card-sub">Response counts and average ratings for each form.</p>
          </div>
        </div>

        {!performance ? (
          <Loading />
        ) : performance.length === 0 ? (
          <div className="empty">No feedback forms yet.</div>
        ) : (
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th>Form</th>
                  <th>Status</th>
                  <th>Responses</th>
                  <th>Average rating</th>
                  <th>Last response</th>
                  <th>Published at</th>
                </tr>
              </thead>
              <tbody>
                {performance.map((item) => (
                  <tr key={item.formId}>
                    <td>
                      <div className="cell-title">{item.title}</div>
                    </td>
                    <td>
                      <StatusBadge status={item.status} />
                    </td>
                    <td>{item.responses}</td>
                    <td className="nowrap">
                      {item.averageRating !== null && item.averageRating !== undefined ? (
                        <>
                          <span className="stars-inline" aria-hidden="true">
                            ★
                          </span>{' '}
                          {formatRating(item.averageRating)}
                        </>
                      ) : (
                        <span className="muted">—</span>
                      )}
                    </td>
                    <td className="nowrap small muted">{formatDateTime(item.lastResponseAt)}</td>
                    <td className="nowrap small muted">{formatDateTime(item.publishedAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  )
}
