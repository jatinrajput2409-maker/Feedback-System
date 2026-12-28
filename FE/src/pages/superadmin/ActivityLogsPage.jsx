import { useEffect, useState } from 'react'
import Alert from '../../components/Alert'
import Loading from '../../components/Loading'
import Pagination from '../../components/Pagination'
import { superAdminApi } from '../../lib/api'
import { PAGE_SIZE } from '../../lib/constants'
import { errorMessage, formatDateTime } from '../../lib/format'

export default function ActivityLogsPage() {
  const [colleges, setColleges] = useState([])
  const [actionInput, setActionInput] = useState('')
  const [filters, setFilters] = useState({ action: '', collegeId: '', page: 0 })
  const [result, setResult] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    let active = true
    superAdminApi
      .colleges({ size: 100, sort: 'name', direction: 'asc' })
      .then((data) => {
        if (active) setColleges(data?.content || [])
      })
      .catch(() => {})
    return () => {
      active = false
    }
  }, [])

  useEffect(() => {
    const timer = window.setTimeout(() => {
      const value = actionInput.trim().toUpperCase()
      setFilters((current) => (current.action === value ? current : { ...current, action: value, page: 0 }))
    }, 400)
    return () => window.clearTimeout(timer)
  }, [actionInput])

  useEffect(() => {
    let active = true

    async function load() {
      setLoading(true)
      setError('')
      try {
        const data = await superAdminApi.activityLogs({
          action: filters.action,
          collegeId: filters.collegeId,
          page: filters.page,
          size: PAGE_SIZE,
        })
        if (active) setResult(data)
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
  }, [filters])

  return (
    <div>
      <div className="page-head">
        <div>
          <h1>Activity logs</h1>
          <p className="page-sub">Audit trail of logins, college changes, admin actions, form changes and feedback submissions.</p>
        </div>
      </div>

      <Alert type="error">{error}</Alert>

      <div className="toolbar">
        <label className="filter-field">
          Action
          <input
            className="control"
            type="search"
            placeholder="e.g. LOGIN, COLLEGE_CREATED"
            value={actionInput}
            onChange={(event) => setActionInput(event.target.value)}
          />
        </label>
        <label className="filter-field">
          College
          <select
            className="control"
            value={filters.collegeId}
            onChange={(event) =>
              setFilters((current) => ({ ...current, collegeId: event.target.value, page: 0 }))
            }
          >
            <option value="">All colleges</option>
            {colleges.map((college) => (
              <option key={college.id} value={college.id}>
                {college.name}
              </option>
            ))}
          </select>
        </label>
      </div>

      <div className="card">
        {loading && !result ? (
          <Loading />
        ) : result && result.content.length === 0 ? (
          <div className="empty">No activity logs match these filters.</div>
        ) : result ? (
          <>
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr>
                    <th>Time</th>
                    <th>Action</th>
                    <th>Entity</th>
                    <th>Description</th>
                    <th>IP address</th>
                  </tr>
                </thead>
                <tbody>
                  {result.content.map((entry) => (
                    <tr key={entry.id}>
                      <td className="nowrap small muted">{formatDateTime(entry.createdAt)}</td>
                      <td>
                        <span className="tag">{entry.action}</span>
                      </td>
                      <td className="small">
                        <div>{entry.entityType || '—'}</div>
                        {entry.entityId ? (
                          <div className="mono muted" title={entry.entityId}>
                            {entry.entityId.slice(0, 8)}…
                          </div>
                        ) : null}
                      </td>
                      <td>{entry.description || '—'}</td>
                      <td className="mono muted">{entry.ipAddress || '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <Pagination
              page={result.page}
              totalPages={result.totalPages}
              totalElements={result.totalElements}
              onChange={(page) => setFilters((current) => ({ ...current, page }))}
            />
          </>
        ) : null}
      </div>
    </div>
  )
}
