import { useEffect, useState } from 'react'
import Alert from '../../components/Alert'
import Loading from '../../components/Loading'
import Modal from '../../components/Modal'
import Pagination from '../../components/Pagination'
import StatusBadge from '../../components/StatusBadge'
import { superAdminApi } from '../../lib/api'
import { PAGE_SIZE } from '../../lib/constants'
import { errorMessage, formatDate } from '../../lib/format'

const EMPTY_FORM = {
  name: '',
  code: '',
  email: '',
  phone: '',
  address: '',
  city: '',
  state: '',
  country: '',
  website: '',
  logoUrl: '',
}

function clean(value) {
  const trimmed = (value || '').trim()
  return trimmed === '' ? null : trimmed
}

function buildPayload(form, includeCode) {
  const payload = {
    name: form.name.trim(),
    email: form.email.trim(),
    phone: clean(form.phone),
    address: clean(form.address),
    city: clean(form.city),
    state: clean(form.state),
    country: clean(form.country),
    website: clean(form.website),
    logoUrl: clean(form.logoUrl),
  }
  if (includeCode) payload.code = form.code.trim()
  return payload
}

export default function CollegesPage() {
  const [searchInput, setSearchInput] = useState('')
  const [filters, setFilters] = useState({ search: '', status: '', page: 0 })
  const [result, setResult] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [refreshKey, setRefreshKey] = useState(0)
  const [modal, setModal] = useState(null)
  const [form, setForm] = useState(EMPTY_FORM)
  const [formError, setFormError] = useState('')
  const [saving, setSaving] = useState(false)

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
        const data = await superAdminApi.colleges({
          search: filters.search,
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
    setModal({ mode: 'create' })
  }

  function openEdit(college) {
    setForm({
      name: college.name || '',
      code: college.code || '',
      email: college.email || '',
      phone: college.phone || '',
      address: college.address || '',
      city: college.city || '',
      state: college.state || '',
      country: college.country || '',
      website: college.website || '',
      logoUrl: college.logoUrl || '',
    })
    setFormError('')
    setModal({ mode: 'edit', college })
  }

  function updateField(field) {
    return (event) => setForm((current) => ({ ...current, [field]: event.target.value }))
  }

  async function handleFormSubmit(event) {
    event.preventDefault()
    setFormError('')
    if (!form.name.trim() || !form.email.trim() || (modal.mode === 'create' && !form.code.trim())) {
      setFormError('Name, code and email are required.')
      return
    }
    setSaving(true)
    try {
      if (modal.mode === 'create') {
        await superAdminApi.createCollege(buildPayload(form, true))
        setModal(null)
        reload('College onboarded successfully.')
      } else {
        await superAdminApi.updateCollege(modal.college.id, buildPayload(form, false))
        setModal(null)
        reload('College details updated successfully.')
      }
    } catch (err) {
      setFormError(errorMessage(err))
    } finally {
      setSaving(false)
    }
  }

  async function toggleStatus(college) {
    setError('')
    setNotice('')
    const next = college.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE'
    try {
      await superAdminApi.updateCollegeStatus(college.id, next)
      reload(`${college.name} is now ${next.toLowerCase()}.`)
    } catch (err) {
      setError(errorMessage(err))
    }
  }

  async function handleDelete(college) {
    const confirmed = window.confirm(
      `Delete "${college.name}"? Its administrators will no longer be able to log in.`,
    )
    if (!confirmed) return
    setError('')
    setNotice('')
    try {
      await superAdminApi.deleteCollege(college.id)
      reload('College deleted successfully.')
    } catch (err) {
      setError(errorMessage(err))
    }
  }

  return (
    <div>
      <div className="page-head">
        <div>
          <h1>Colleges</h1>
          <p className="page-sub">Onboard colleges, update their details and control their access.</p>
        </div>
        <button type="button" className="btn btn-primary" onClick={openCreate}>
          + Onboard college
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
            placeholder="Name, code, email or city"
            value={searchInput}
            onChange={(event) => setSearchInput(event.target.value)}
          />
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
          <div className="empty">No colleges match these filters.</div>
        ) : result ? (
          <>
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr>
                    <th>College</th>
                    <th>Contact</th>
                    <th>Admins</th>
                    <th>Forms</th>
                    <th>Status</th>
                    <th>Created</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {result.content.map((college) => (
                    <tr key={college.id}>
                      <td>
                        <div className="cell-title">{college.name}</div>
                        <div className="cell-sub">{college.code}</div>
                      </td>
                      <td>
                        <div className="cell-title" style={{ fontWeight: 500 }}>
                          {college.email}
                        </div>
                        <div className="cell-sub">
                          {[college.city, college.state, college.country].filter(Boolean).join(', ') || '—'}
                        </div>
                      </td>
                      <td>{college.adminCount}</td>
                      <td>{college.formCount}</td>
                      <td>
                        <StatusBadge status={college.status} />
                      </td>
                      <td className="nowrap small muted">{formatDate(college.createdAt)}</td>
                      <td>
                        <div className="row-actions">
                          <button type="button" className="btn btn-secondary btn-sm" onClick={() => openEdit(college)}>
                            Edit
                          </button>
                          <button type="button" className="btn btn-secondary btn-sm" onClick={() => toggleStatus(college)}>
                            {college.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}
                          </button>
                          <button type="button" className="btn btn-danger btn-sm" onClick={() => handleDelete(college)}>
                            Delete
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

      {modal && (
        <Modal
          title={modal.mode === 'create' ? 'Onboard new college' : 'Edit college'}
          onClose={() => setModal(null)}
          size="lg"
          footer={
            <>
              <button type="button" className="btn btn-secondary" onClick={() => setModal(null)}>
                Cancel
              </button>
              <button type="submit" form="college-form" className="btn btn-primary" disabled={saving}>
                {saving ? 'Saving…' : modal.mode === 'create' ? 'Create college' : 'Save changes'}
              </button>
            </>
          }
        >
          <Alert type="error">{formError}</Alert>
          <form id="college-form" onSubmit={handleFormSubmit} noValidate>
            <div className="field-row">
              <label className="field">
                <span className="label-text">College name *</span>
                <input className="control" value={form.name} onChange={updateField('name')} maxLength={150} required />
              </label>
              <label className="field">
                <span className="label-text">College code *</span>
                <input
                  className="control"
                  value={form.code}
                  onChange={updateField('code')}
                  maxLength={50}
                  disabled={modal.mode === 'edit'}
                  placeholder="e.g. ABC-ENG"
                  required
                />
                <span className="hint">
                  {modal.mode === 'edit' ? 'The code cannot be changed after creation.' : 'Letters, digits, hyphen and underscore only.'}
                </span>
              </label>
            </div>
            <div className="field-row">
              <label className="field">
                <span className="label-text">Official email *</span>
                <input
                  className="control"
                  type="email"
                  value={form.email}
                  onChange={updateField('email')}
                  maxLength={150}
                  required
                />
              </label>
              <label className="field">
                <span className="label-text">Phone</span>
                <input className="control" value={form.phone} onChange={updateField('phone')} maxLength={20} placeholder="+91 9876543210" />
              </label>
            </div>
            <label className="field">
              <span className="label-text">Address</span>
              <input className="control" value={form.address} onChange={updateField('address')} maxLength={255} />
            </label>
            <div className="field-row">
              <label className="field">
                <span className="label-text">City</span>
                <input className="control" value={form.city} onChange={updateField('city')} maxLength={100} />
              </label>
              <label className="field">
                <span className="label-text">State</span>
                <input className="control" value={form.state} onChange={updateField('state')} maxLength={100} />
              </label>
            </div>
            <div className="field-row">
              <label className="field">
                <span className="label-text">Country</span>
                <input className="control" value={form.country} onChange={updateField('country')} maxLength={100} />
              </label>
              <label className="field">
                <span className="label-text">Website</span>
                <input className="control" value={form.website} onChange={updateField('website')} maxLength={255} placeholder="https://" />
              </label>
            </div>
            <label className="field">
              <span className="label-text">Logo URL</span>
              <input className="control" value={form.logoUrl} onChange={updateField('logoUrl')} maxLength={500} placeholder="https://example.com/logo.png" />
              <span className="hint">Optional. Used in PDF reports.</span>
            </label>
          </form>
        </Modal>
      )}
    </div>
  )
}
