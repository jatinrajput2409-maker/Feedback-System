import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import Alert from '../../components/Alert'
import Loading from '../../components/Loading'
import StatusBadge from '../../components/StatusBadge'
import { superAdminApi } from '../../lib/api'
import { errorMessage, formatDateTime } from '../../lib/format'

export default function SuperAdminDashboard() {
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    let active = true

    async function load() {
      setLoading(true)
      setError('')
      try {
        const result = await superAdminApi.dashboard()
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
          <h1>Platform dashboard</h1>
          <p className="page-sub">Colleges, administrators and feedback activity across the platform.</p>
        </div>
        <div className="btn-row">
          <Link className="btn btn-secondary" to="/superadmin/colleges">
            Manage colleges
          </Link>
          <Link className="btn btn-primary" to="/superadmin/admins">
            Manage administrators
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
              <span className="stat-label">Total colleges</span>
              <span className="stat-value accent">{data.totalColleges}</span>
              <span className="stat-sub">{data.activeColleges} active · {data.inactiveColleges} inactive</span>
            </div>
            <div className="stat">
              <span className="stat-label">Active colleges</span>
              <span className="stat-value">{data.activeColleges}</span>
              <span className="stat-sub">Can use admin features</span>
            </div>
            <div className="stat">
              <span className="stat-label">Inactive colleges</span>
              <span className="stat-value">{data.inactiveColleges}</span>
              <span className="stat-sub">Admin access blocked</span>
            </div>
            <div className="stat">
              <span className="stat-label">Total admins</span>
              <span className="stat-value accent">{data.totalAdmins}</span>
              <span className="stat-sub">{data.activeAdmins} active</span>
            </div>
            <div className="stat">
              <span className="stat-label">Feedback forms</span>
              <span className="stat-value">{data.totalForms}</span>
              <span className="stat-sub">{data.publishedForms} published</span>
            </div>
            <div className="stat">
              <span className="stat-label">Total responses</span>
              <span className="stat-value">{data.totalResponses}</span>
              <span className="stat-sub">Across all colleges</span>
            </div>
          </div>

          <div className="grid-2">
            <section className="card">
              <div className="card-head">
                <div>
                  <h2 className="card-title">Recently onboarded colleges</h2>
                  <p className="card-sub">The five newest colleges on the platform.</p>
                </div>
                <Link className="btn btn-ghost btn-sm" to="/superadmin/colleges">
                  View all →
                </Link>
              </div>

              {data.recentColleges?.length ? (
                <div className="table-wrap">
                  <table className="table">
                    <thead>
                      <tr>
                        <th>College</th>
                        <th>Status</th>
                        <th>Created</th>
                      </tr>
                    </thead>
                    <tbody>
                      {data.recentColleges.map((college) => (
                        <tr key={college.id}>
                          <td>
                            <div className="cell-title">{college.name}</div>
                            <div className="cell-sub">
                              {college.code} · {college.email}
                            </div>
                          </td>
                          <td>
                            <StatusBadge status={college.status} />
                          </td>
                          <td className="nowrap small muted">{formatDateTime(college.createdAt)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              ) : (
                <div className="empty">No colleges yet. Onboard the first college to get started.</div>
              )}
            </section>

            <section className="card">
              <div className="card-head">
                <div>
                  <h2 className="card-title">Recent activity</h2>
                  <p className="card-sub">Latest events recorded on the platform.</p>
                </div>
                <Link className="btn btn-ghost btn-sm" to="/superadmin/logs">
                  All logs →
                </Link>
              </div>

              {data.recentActivity?.length ? (
                <div className="detail-list">
                  {data.recentActivity.map((entry) => (
                    <div className="detail-item" key={entry.id}>
                      <div className="btn-row" style={{ marginBottom: 4 }}>
                        <span className="tag">{entry.action}</span>
                        <span className="small muted">{formatDateTime(entry.createdAt)}</span>
                      </div>
                      <p className="detail-a">{entry.description || '—'}</p>
                    </div>
                  ))}
                </div>
              ) : (
                <div className="empty">No activity recorded yet.</div>
              )}
            </section>
          </div>
        </div>
      ) : null}
    </div>
  )
}
