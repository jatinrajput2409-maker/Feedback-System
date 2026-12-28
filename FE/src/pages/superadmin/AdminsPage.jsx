import { useEffect, useState } from 'react'
import Alert from '../../components/Alert'
import Loading from '../../components/Loading'
import Modal from '../../components/Modal'
import Pagination from '../../components/Pagination'
import StatusBadge from '../../components/StatusBadge'
import { superAdminApi } from '../../lib/api'
import { PAGE_SIZE } from '../../lib/constants'
import { copyToClipboard, errorMessage, formatDateTime } from '../../lib/format'

const EMPTY_FORM = { fullName: '', email: '', phone: '', collegeId: '', password: '' }

function Credentials({ credentials }) {
  const [copied, setCopied] = useState('')

  async function copy(label, value) {
    const ok = await copyToClipboard(value)
    if (ok) {
      setCopied(label)
      window.setTimeout(() => setCopied(''), 1800)
    }
  }

  return (
    <div className="credential-box">
      <strong>{credentials.note || 'Share these credentials securely.'}</strong>
      <div className="small">Email</div>
      <code>{credentials.email}</code>
      <button type="button" className="btn btn-secondary btn-sm" onClick={() => copy('email', credentials.email)}>
        {copied === 'email' ? 'Copied!' : 'Copy email'}
      </button>
      <div className="small" style={{ marginTop: 10 }}>
        Temporary password
      </div>
      <code>{credentials.password}</code>
      <button type="button" className="btn btn-secondary btn-sm" onClick={() => copy('password', credentials.password)}>
        {copied === 'password' ? 'Copied!' : 'Copy password'}
      </button>
      <p>This temporary password is shown only once. Ask the administrator to change it after the first login.</p>
    </div>
  )
}

export default function AdminsPage() {
  const [colleges, setColleges] = useState([])
  const [searchInput, setSearchInput] = useState('')
  const [filters, setFilters] = useState({ search: '', collegeId: '', status: '', page: 0 })
  const [result, setResult] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [refreshKey, setRefreshKey] = useState(0)

  const [modal, setModal] = useState(null)
  const [form, setForm] = useState(EMPTY_FORM)
  const [resetPassword, setResetPassword] = useState('')
  const [formError, setFormError] = useState('')
  const [saving, setSaving] = useState(false)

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
  }, [refreshKey])

  useEffect(() => {
    const timer = window.setTimeout(() => {
      const value = searchInput.trim()
      setFilters((current) => (current.search === value ? current : { ...current, search: value, page: 0 }))
    }, 400)
    return () => window.clearTimeout(timer)
  }, [searchInput])

  useEffect(() => {
    let active = true

    async function load() {
      setLoading(true)
      setError('')
      try {
        const data = await superAdminApi.admins({
          search: filters.search,
          collegeId: filters.collegeId,
          status: filters.status,
          page: filters.page,
          size: PAGE_SIZE,
          sort: 'createdAt',
          direction: 'desc',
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
  }, [filters, refreshKey])

  function reload(message) {
    if (message) setNotice(message)
    setRefreshKey((key) => key + 1)
  }

  function openCreate() {
    setForm(EMPTY_FORM)
    setFormError('')
    setModal({ type: 'create' })
  }

  function openEdit(admin) {
    setForm({
      fullName: admin.fullName || '',
      email: admin.email || '',
      phone: admin.phone || '',
      collegeId: admin.collegeId || '',
      password: '',
    })
    setFormError('')
    setModal({ type: 'edit', admin })
  }

  function openReset(admin) {
    setResetPassword('')
    setFormError('')
    setModal({ type: 'reset', admin })
  }

  function updateField(field) {
    return (event) => setForm((current) => ({ ...current, [field]: event.target.value }))
  }

  async function handleFormSubmit(event) {
    event.preventDefault()
    setFormError('')
    if (!form.fullName.trim() || !form.email.trim()) {
      setFormError('Full name and email are required.')
      return
    }
    if (modal.type !== 'edit' && !form.collegeId) {
      setFormError('Select the college for this administrator.')
      return
    }

    setSaving(true)
    try {
      if (modal.type === 'create') {
        const created = await superAdminApi.createAdmin({
          collegeId: form.collegeId,
          fullName: form.fullName.trim(),
          email: form.email.trim(),
          phone: form.phone.trim() || null,
          password: form.password.trim() || null,
        })
        reload()
        if (created.temporaryPassword) {
          setModal({
            type: 'credentials',
            title: 'Administrator created',
            credentials: {
              email: created.email,
              password: created.temporaryPassword,
              note: 'Administrator created successfully. Share these credentials securely.',
            },
          })
        } else {
          setModal(null)
          setNotice('Administrator created successfully.')
        }
      } else {
        await superAdminApi.updateAdmin(modal.admin.id, {
          fullName: form.fullName.trim(),
          email: form.email.trim(),
          phone: form.phone.trim() || null,
          collegeId: form.collegeId || null,
        })
        setModal(null)
        reload('Administrator updated successfully.')
      }
    } catch (err) {
      setFormError(errorMessage(err))
    } finally {
      setSaving(false)
    }
  }

  async function handleResetSubmit(event) {
    event.preventDefault()
    setFormError('')
    const password = resetPassword.trim()
    if (password && password.length < 8) {
      setFormError('New password must be at least 8 characters long.')
      return
    }
    setSaving(true)
    try {
      const response = await superAdminApi.resetAdminPassword(modal.admin.id, password || null)
      reload()
      if (response.temporaryPassword) {
        setModal({
          type: 'credentials',
          title: 'Password reset',
          credentials: {
            email: response.email,
            password: response.temporaryPassword,
            note: 'Password reset successfully. Share the temporary password securely.',
          },
        })
      } else {
        setModal(null)
        setNotice('Password reset successfully.')
      }
    } catch (err) {
      setFormError(errorMessage(err))
    } finally {
      setSaving(false)
    }
  }

  async function toggleStatus(admin) {
    setError('')
    setNotice('')
    const next = admin.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE'
    try {
      await superAdminApi.updateAdminStatus(admin.id, next)
      reload(`${admin.email} is now ${next.toLowerCase()}.`)
    } catch (err) {
      setError(errorMessage(err))
    }
  }

  return (
    <div>
      <div className="page-head">
        <div>
          <h1>College administrators</h1>
          <p className="page-sub">Create administrator accounts, assign them to colleges and reset passwords.</p>
        </div>
        <button type="button" className="btn btn-primary" onClick={openCreate} disabled={colleges.length === 0}>
          + Add administrator
        </button>
      </div>

      <Alert type="success">{notice}</Alert>
      <Alert type="error">{error}</Alert>

      <div className="toolbar">
        <label className="filter-field wide">
          Search
          <input
            className="control"
            type="search"
            placeholder="Name or email"
            value={searchInput}
            onChange={(event) => setSearchInput(event.target.value)}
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
        <label className="filter-field narrow">
          Status
          <select
            className="control"
            value={filters.status}
            onChange={(event) =>
              setFilters((current) => ({ ...current, status: event.target.value, page: 0 }))
            }
          >
            <option value="">All statuses</option>
            <option value="ACTIVE">Active</option>
            <option value="INACTIVE">Inactive</option>
          </select>
        </label>
      </div>

      <div className="card">
        {loading && !result ? (
          <Loading />
        ) : result && result.content.length === 0 ? (
          <div className="empty">
            No administrators found. {colleges.length === 0 ? 'Onboard a college first, then add its administrator.' : ''}
          </div>
        ) : result ? (
          <>
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr>
                    <th>Administrator</th>
                    <th>College</th>
                    <th>Status</th>
                    <th>Last login</th>
                    <th>Created</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {result.content.map((admin) => (
                    <tr key={admin.id}>
                      <td>
                        <div className="cell-title">{admin.fullName}</div>
                        <div className="cell-sub">{admin.email}</div>
                      </td>
                      <td>
                        <div className="cell-title" style={{ fontWeight: 500 }}>
                          {admin.collegeName || '—'}
                        </div>
                        <div className="cell-sub">{admin.collegeCode || ''}</div>
                      </td>
                      <td>
                        <StatusBadge status={admin.status} />
                      </td>
                      <td className="nowrap small muted">{formatDateTime(admin.lastLoginAt)}</td>
                      <td className="nowrap small muted">{formatDateTime(admin.createdAt)}</td>
                      <td>
                        <div className="row-actions">
                          <button type="button" className="btn btn-secondary btn-sm" onClick={() => openEdit(admin)}>
                            Edit
                          </button>
                          <button type="button" className="btn btn-secondary btn-sm" onClick={() => toggleStatus(admin)}>
                            {admin.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}
                          </button>
                          <button type="button" className="btn btn-secondary btn-sm" onClick={() => openReset(admin)}>
                            Reset password
                          </button>
                        </div>
                      </td>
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

      {modal && modal.type === 'create' && (
        <Modal
          title="Add college administrator"
          onClose={() => setModal(null)}
          footer={
            <>
              <button type="button" className="btn btn-secondary" onClick={() => setModal(null)}>
                Cancel
              </button>
              <button type="submit" form="admin-create-form" className="btn btn-primary" disabled={saving}>
                {saving ? 'Creating…' : 'Create administrator'}
              </button>
            </>
          }
        >
          <Alert type="error">{formError}</Alert>
          <form id="admin-create-form" onSubmit={handleFormSubmit} noValidate>
            <div className="field-row">
              <label className="field">
                <span className="label-text">Full name *</span>
                <input className="control" value={form.fullName} onChange={updateField('fullName')} maxLength={150} required />
              </label>
              <label className="field">
                <span className="label-text">Email *</span>
                <input className="control" type="email" value={form.email} onChange={updateField('email')} maxLength={150} required />
              </label>
            </div>
            <div className="field-row">
              <label className="field">
                <span className="label-text">College *</span>
                <select className="control" value={form.collegeId} onChange={updateField('collegeId')} required>
                  <option value="">Select a college</option>
                  {colleges.map((college) => (
                    <option key={college.id} value={college.id}>
                      {college.name} {college.status === 'ACTIVE' ? '' : '(inactive)'}
                    </option>
                  ))}
                </select>
              </label>
              <label className="field">
                <span className="label-text">Phone</span>
                <input className="control" value={form.phone} onChange={updateField('phone')} maxLength={20} />
              </label>
            </div>
            <label className="field">
              <span className="label-text">Password</span>
              <input
                className="control"
                type="text"
                autoComplete="off"
                value={form.password}
                onChange={updateField('password')}
                maxLength={100}
                placeholder="Leave blank to generate a temporary password"
              />
              <span className="hint">If blank, a 12-character temporary password is generated and shown once.</span>
            </label>
          </form>
        </Modal>
      )}

      {modal && modal.type === 'edit' && (
        <Modal
          title="Edit administrator"
          onClose={() => setModal(null)}
          footer={
            <>
              <button type="button" className="btn btn-secondary" onClick={() => setModal(null)}>
                Cancel
              </button>
              <button type="submit" form="admin-edit-form" className="btn btn-primary" disabled={saving}>
                {saving ? 'Saving…' : 'Save changes'}
              </button>
            </>
          }
        >
          <Alert type="error">{formError}</Alert>
          <form id="admin-edit-form" onSubmit={handleFormSubmit} noValidate>
            <div className="field-row">
              <label className="field">
                <span className="label-text">Full name *</span>
                <input className="control" value={form.fullName} onChange={updateField('fullName')} maxLength={150} required />
              </label>
              <label className="field">
                <span className="label-text">Email *</span>
                <input className="control" type="email" value={form.email} onChange={updateField('email')} maxLength={150} required />
              </label>
            </div>
            <div className="field-row">
              <label className="field">
                <span className="label-text">College</span>
                <select className="control" value={form.collegeId} onChange={updateField('collegeId')}>
                  {colleges.map((college) => (
                    <option key={college.id} value={college.id}>
                      {college.name} {college.status === 'ACTIVE' ? '' : '(inactive)'}
                    </option>
                  ))}
                </select>
              </label>
              <label className="field">
                <span className="label-text">Phone</span>
                <input className="control" value={form.phone} onChange={updateField('phone')} maxLength={20} />
              </label>
            </div>
          </form>
        </Modal>
      )}

      {modal && modal.type === 'reset' && (
        <Modal
          title="Reset administrator password"
          onClose={() => setModal(null)}
          footer={
            <>
              <button type="button" className="btn btn-secondary" onClick={() => setModal(null)}>
                Cancel
              </button>
              <button type="submit" form="admin-reset-form" className="btn btn-primary" disabled={saving}>
                {saving ? 'Resetting…' : 'Reset password'}
              </button>
            </>
          }
        >
          <p className="muted small" style={{ marginTop: 0 }}>
            Resetting the password for <strong>{modal.admin.email}</strong> revokes all active sessions of this administrator.
          </p>
          <Alert type="error">{formError}</Alert>
          <form id="admin-reset-form" onSubmit={handleResetSubmit} noValidate>
            <label className="field">
              <span className="label-text">New password</span>
              <input
                className="control"
                type="text"
                autoComplete="off"
                value={resetPassword}
                onChange={(event) => setResetPassword(event.target.value)}
                maxLength={100}
                placeholder="Leave blank to generate a temporary password"
              />
              <span className="hint">At least 8 characters when provided.</span>
            </label>
          </form>
        </Modal>
      )}

      {modal && modal.type === 'credentials' && (
        <Modal
          title={modal.title}
          onClose={() => setModal(null)}
          footer={
            <button type="button" className="btn btn-primary" onClick={() => setModal(null)}>
              Done
            </button>
          }
        >
          <Credentials credentials={modal.credentials} />
        </Modal>
      )}
    </div>
  )
}
