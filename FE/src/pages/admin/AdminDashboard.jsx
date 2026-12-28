import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import Alert from '../../components/Alert'
import Loading from '../../components/Loading'
import MonthChart from '../../components/MonthChart'
import RatingBars from '../../components/RatingBars'
import { adminApi } from '../../lib/api'
import { errorMessage, formatDateTime, formatRating } from '../../lib/format'

function Stars({ rating }) {
  const value = Math.round(Number(rating) || 0)
  return (
    <span className="stars-inline" aria-label={`${formatRating(rating)} out of 5`}>
      {'★'.repeat(Math.max(0, Math.min(5, value)))}
      <span className="off">{'★'.repeat(Math.max(0, 5 - value))}</span>
    </span>
  )
}

export default function AdminDashboard() {
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    let active = true

    async function load() {
      setLoading(true)
      setError('')
      try {
        const result = await adminApi.dashboard()
        if (active) setData(result)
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
  }, [])

  return (
    <div>
      <div className="page-head">
        <div>
          <h1>College dashboard</h1>
          <p className="page-sub">Overview of your feedback forms, responses and ratings.</p>
        </div>
        <div className="btn-row">
          <Link className="btn btn-secondary" to="/admin/responses">
            View responses
          </Link>
          <Link className="btn btn-primary" to="/admin/forms">
            Manage forms
          </Link>
        </div>
      </div>

      <Alert type="error">{error}</Alert>

      {loading && !data ? (
        <div className="card">
          <Loading />
        </div>
      ) : null}

      {data ? (
        <div className="stack">
          <div className="grid-stats">
            <div className="stat">
              <span className="stat-label">Total forms</span>
              <span className="stat-value accent">{data.totalForms}</span>
              <span className="stat-sub">{data.draftForms} draft · {data.closedForms} closed · {data.archivedForms} archived</span>
            </div>
            <div className="stat">
              <span className="stat-label">Published forms</span>
              <span className="stat-value">{data.publishedForms}</span>
              <span className="stat-sub">Accepting public feedback</span>
            </div>
            <div className="stat">
              <span className="stat-label">Total responses</span>
              <span className="stat-value accent">{data.totalResponses}</span>
              <span className="stat-sub">{data.responsesThisMonth} received this month</span>
            </div>
            <div className="stat">
              <span className="stat-label">Average rating</span>
              <span className="stat-value">{formatRating(data.averageRating)}</span>
              <span className="stat-sub">Out of 5, from rating answers</span>
            </div>
          </div>

          <div className="grid-2 equal">
            <section className="card">
              <div className="card-head">
                <div>
                  <h2 className="card-title">Rating distribution</h2>
                  <p className="card-sub">How respondents rated your forms.</p>
                </div>
              </div>
              <RatingBars distribution={data.ratingDistribution || []} />
            </section>

            <section className="card">
              <div className="card-head">
                <div>
                  <h2 className="card-title">Monthly feedback trend</h2>
                  <p className="card-sub">Responses received in the last 12 months.</p>
                </div>
              </div>
              <MonthChart trends={data.monthlyTrends || []} />
            </section>
          </div>

          <section className="card">
            <div className="card-head">
              <div>
                <h2 className="card-title">Recent responses</h2>
                <p className="card-sub">The five newest feedback submissions.</p>
              </div>
              <Link className="btn btn-ghost btn-sm" to="/admin/responses">
                View all →
              </Link>
            </div>

            {data.recentResponses?.length ? (
              <div className="table-wrap">
                <table className="table">
                  <thead>
                    <tr>
                      <th>Submitted</th>
                      <th>Form</th>
                      <th>Respondent</th>
                      <th>Average rating</th>
                    </tr>
                  </thead>
                  <tbody>
                    {data.recentResponses.map((response) => (
                      <tr key={response.id}>
                        <td className="nowrap small muted">{formatDateTime(response.submittedAt)}</td>
                        <td>
                          <div className="cell-title">{response.formTitle || '—'}</div>
                        </td>
                        <td>
                          {response.anonymous ? (
                            <span className="tag">Anonymous</span>
                          ) : (
                            <>
                              <div className="cell-title" style={{ fontWeight: 500 }}>
                                {response.respondentName || '—'}
                              </div>
                              <div className="cell-sub">{response.respondentEmail || ''}</div>
                            </>
                          )}
                        </td>
                        <td className="nowrap">
                          {response.averageRating !== null && response.averageRating !== undefined ? (
                            <>
                              <Stars rating={response.averageRating} />{' '}
                              <span className="small muted">{formatRating(response.averageRating)}</span>
                            </>
                          ) : (
                            <span className="muted">—</span>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ) : (
              <div className="empty">No feedback responses yet. Publish a form and share its link to start collecting feedback.</div>
            )}
          </section>
        </div>
      ) : null}
    </div>
  )
}
