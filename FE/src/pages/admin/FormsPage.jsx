import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import Alert from '../../components/Alert'
import Loading from '../../components/Loading'
import Modal from '../../components/Modal'
import Pagination from '../../components/Pagination'
import StatusBadge from '../../components/StatusBadge'
import { adminApi } from '../../lib/api'
import { PAGE_SIZE } from '../../lib/constants'
import { copyToClipboard, errorMessage, formatDateTime } from '../../lib/format'

const EMPTY_FORM = { title: '', description: '', allowAnonymous: true, successMessage: '' }

export default function FormsPage() {
  const navigate = useNavigate()
  const [searchInput, setSearchInput] = useState('')
  const [filters, setFilters] = useState({ search: '', status: '', page: 0 })
  const [result, setResult] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [refreshKey, setRefreshKey] = useState(0)
  const [createOpen, setCreateOpen] = useState(false)
  const [form, setForm] = useState(EMPTY_FORM)
  const [formError, setFormError] = useState('')
  const [saving, setSaving] = useState(false)
  const [copiedId, setCopiedId] = useState('')
  const [busyId, setBusyId] = useState('')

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
        const data = await adminApi.forms({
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
    setCreateOpen(true)
  }

  async function handleCreate(event) {
    event.preventDefault()
    setFormError('')
    if (!form.title.trim()) {
      setFormError('Form title is required.')
      return
    }
    setSaving(true)
    try {
      const created = await adminApi.createForm({
        title: form.title.trim(),
        description: form.description.trim() || null,
        allowAnonymous: form.allowAnonymous,
        successMessage: form.successMessage.trim() || null,
      })
      setCreateOpen(false)
      navigate(`/admin/forms/${created.id}`)
    } catch (err) {
      setFormError(errorMessage(err))
    } finally {
      setSaving(false)
    }
  }

  async function copyLink(item) {
    const ok = await copyToClipboard(item.publicUrl)
    if (ok) {
      setCopiedId(item.id)
      window.setTimeout(() => setCopiedId(''), 1800)
    } else {
      setError('Could not copy the link. Copy it from the form builder instead.')
    }
  }

  async function togglePublish(item) {
    setError('')
    setNotice('')
    setBusyId(item.id)
    const shouldPublish = item.status !== 'PUBLISHED'
    try {
      await adminApi.publishForm(item.id, shouldPublish)
      reload(shouldPublish ? `"${item.title}" is now published.` : `"${item.title}" was unpublished and is now a draft.`)
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setBusyId('')
    }
  }

  async function handleDelete(item) {
    const confirmed = window.confirm(
      `Delete "${item.title}"? The public link and QR code will stop working.`,
    )
    if (!confirmed) return
    setError('')
    setNotice('')
    setBusyId(item.id)
    try {
      await adminApi.deleteForm(item.id)
      reload('Feedback form deleted successfully.')
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setBusyId('')
    }
  }

  return (
    <div>
      <div className="page-head">
        <div>
          <h1>Feedback forms</h1>
          <p className="page-sub">Create feedback forms, add questions, publish them and share public links or QR codes.</p>
        </div>
        <button type="button" className="btn btn-primary" onClick={openCreate}>
          + New form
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
            placeholder="Form title or description"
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
            <option value="DRAFT">Draft</option>
            <option value="PUBLISHED">Published</option>
            <option value="CLOSED">Closed</option>
            <option value="ARCHIVED">Archived</option>
          </select>
        </label>
      </div>

      <div className="card">
        {loading && !result ? (
          <Loading />
        ) : result && result.content.length === 0 ? (
          <div className="empty">
            {filters.search || filters.status
              ? 'No feedback forms match these filters.'
              : 'No feedback forms yet. Create your first form to start collecting feedback.'}
          </div>
        ) : result ? (
          <>
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr>
                    <th>Form</th>
                    <th>Status</th>
                    <th>Questions</th>
                    <th>Responses</th>
                    <th>Created</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {result.content.map((item) => (
                    <tr key={item.id}>
                      <td>
                        <div className="cell-title">
                          <Link to={`/admin/forms/${item.id}`} style={{ textDecoration: 'none' }}>
                            {item.title}
                          </Link>
                        </div>
                        <div className="cell-sub">{item.allowAnonymous ? 'Anonymous responses allowed' : 'Respondent name and email required'}</div>
                      </td>
                      <td>
                        <StatusBadge status={item.status} />
                      </td>
                      <td>{item.questionCount}</td>
                      <td>{item.responseCount}</td>
                      <td className="nowrap small muted">{formatDateTime(item.createdAt)}</td>
                      <td>
                        <div className="row-actions">
                          <Link className="btn btn-primary btn-sm" to={`/admin/forms/${item.id}`}>
                            Open
                          </Link>
                          <button type="button" className="btn btn-secondary btn-sm" onClick={() => copyLink(item)}>
                            {copiedId === item.id ? 'Copied!' : 'Copy link'}
                          </button>
                          {item.status !== 'ARCHIVED' && (
                            <button
                              type="button"
                              className="btn btn-secondary btn-sm"
                              disabled={busyId === item.id}
                              onClick={() => togglePublish(item)}
                            >
                              {item.status === 'PUBLISHED' ? 'Unpublish' : 'Publish'}
                            </button>
                          )}
                          <button
                            type="button"
                            className="btn btn-danger btn-sm"
                            disabled={busyId === item.id}
                            onClick={() => handleDelete(item)}
                          >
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

      {createOpen && (
        <Modal
          title="Create feedback form"
          onClose={() => setCreateOpen(false)}
          footer={
            <>
              <button type="button" className="btn btn-secondary" onClick={() => setCreateOpen(false)}>
                Cancel
              </button>
              <button type="submit" form="create-form" className="btn btn-primary" disabled={saving}>
                {saving ? 'Creating…' : 'Create form'}
              </button>
            </>
          }
        >
          <Alert type="error">{formError}</Alert>
          <form id="create-form" onSubmit={handleCreate} noValidate>
            <label className="field">
              <span className="label-text">Form title *</span>
              <input
                className="control"
                value={form.title}
                onChange={(event) => setForm((current) => ({ ...current, title: event.target.value }))}
                maxLength={150}
                placeholder="e.g. Semester Feedback 2026"
                required
              />
            </label>
            <label className="field">
              <span className="label-text">Description</span>
              <textarea
                className="control"
                rows="3"
                value={form.description}
                onChange={(event) => setForm((current) => ({ ...current, description: event.target.value }))}
                maxLength={4000}
                placeholder="Tell respondents what this form is about"
              />
            </label>
            <label className="check">
              <input
                type="checkbox"
                checked={form.allowAnonymous}
                onChange={(event) => setForm((current) => ({ ...current, allowAnonymous: event.target.checked }))}
              />
              Allow anonymous responses (do not ask for name and email)
            </label>
            <label className="field">
              <span className="label-text">Success message</span>
              <input
                className="control"
                value={form.successMessage}
                onChange={(event) => setForm((current) => ({ ...current, successMessage: event.target.value }))}
                maxLength={500}
                placeholder="Thank you for your feedback!"
              />
            </label>
            <p className="muted small" style={{ margin: 0 }}>
              Next step: add questions to the form and publish it to generate the public link and QR code.
            </p>
          </form>
        </Modal>
      )}
    </div>
  )
}
