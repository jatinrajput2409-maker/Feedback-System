import { useEffect, useState } from 'react'
import Alert from '../../components/Alert'
import Loading from '../../components/Loading'
import StatusBadge from '../../components/StatusBadge'
import { superAdminApi } from '../../lib/api'
import { errorMessage } from '../../lib/format'
import { ADMIN_MODULES } from '../../lib/modules'

export default function AccessControlPage() {
  const [colleges, setColleges] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [savingKey, setSavingKey] = useState('')

  useEffect(() => {
    let active = true

    async function load() {
      setLoading(true)
      setError('')
      try {
        const data = await superAdminApi.accessControl()
        if (active) setColleges(data)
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

  async function toggleModule(college, module) {
    const current = college.enabledModules || []
    const turnOn = !current.includes(module.key)
    const next = turnOn
      ? ADMIN_MODULES.map((item) => item.key).filter((key) => key === module.key || current.includes(key))
      : current.filter((key) => key !== module.key)

    setError('')
    setNotice('')
    setSavingKey(`${college.id}:${module.key}`)
    try {
      const updated = await superAdminApi.updateAccessControl(college.id, next)
      setColleges((list) => list.map((item) => (item.id === college.id ? updated : item)))
      setNotice(
        `${module.label} is now ${turnOn ? 'visible' : 'hidden'} for ${college.name} admins. They will see the change after they reload the page.`,
      )
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setSavingKey('')
    }
  }

  return (
    <div>
      <div className="page-head">
        <div>
          <h1>Access Control</h1>
          <p className="page-sub">
            Turn a module on or off to choose what each college admin sees.
          </p>
        </div>
      </div>

      <Alert type="success">{notice}</Alert>
      <Alert type="error">{error}</Alert>

      <div className="card">
        {loading && !colleges ? (
          <Loading />
        ) : colleges && colleges.length === 0 ? (
          <div className="empty">No colleges yet. Onboard a college to set its module access.</div>
        ) : colleges ? (
          <div className="table-wrap">
            <table className="table access-table">
              <thead>
                <tr>
                  <th>College</th>
                  <th>Status</th>
                  {ADMIN_MODULES.map((module) => (
                    <th key={module.key} className="module-head">
                      {module.label}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {colleges.map((college) => (
                  <tr key={college.id}>
                    <td>
                      <div className="cell-title">{college.name}</div>
                      <div className="cell-sub">{college.code}</div>
                    </td>
                    <td>
                      <StatusBadge status={college.status} />
                    </td>
                    {ADMIN_MODULES.map((module) => {
                      const enabled = (college.enabledModules || []).includes(module.key)
                      const saving = savingKey === `${college.id}:${module.key}`
                      return (
                        <td key={module.key} className="toggle-cell">
                          <label className="switch" title={`${module.label} for ${college.name}`}>
                            <input
                              type="checkbox"
                              checked={enabled}
                              disabled={saving}
                              onChange={() => toggleModule(college, module)}
                              aria-label={`Show ${module.label} to ${college.name} admins`}
                            />
                            <span className="switch-track" aria-hidden="true" />
                          </label>
                        </td>
                      )
                    })}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : null}
      </div>
    </div>
  )
}
