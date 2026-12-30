import { useEffect, useState } from 'react'
import Alert from '../../components/Alert'
import Loading from '../../components/Loading'
import Modal from '../../components/Modal'
import Pagination from '../../components/Pagination'
import { adminApi } from '../../lib/api'
import { PAGE_SIZE, RATINGS } from '../../lib/constants'
import { errorMessage, formatDateTime, formatRating } from '../../lib/format'

const EMPTY_FILTERS = { search: '', formId: '', from: '', to: '', minRating: '', maxRating: '', page: 0 }

async function fetchFormsWithRetry() {
  let lastError = null
  for (let attempt = 0; attempt < 3; attempt += 1) {
    try {
      const data = await adminApi.forms({ size: 100, sort: 'createdAt', direction: 'desc' })
      return data?.content || []
    } catch (err) {
      lastError = err
      if (attempt < 2) {
        await new Promise((resolve) => window.setTimeout(resolve, 1200 * (attempt + 1)))
      }
    }
  }
  throw lastError
}

function Stars({ rating }) {
  const value = Math.round(Number(rating) || 0)
  return (
    <span className="stars-inline" aria-hidden="true">
      {'★'.repeat(Math.max(0, Math.min(5, value)))}
      <span className="off">{'★'.repeat(Math.max(0, 5 - value))}</span>
    </span>
  )
}

export default function ResponsesPage() {
  const [forms, setForms] = useState([])
  const [formsLoading, setFormsLoading] = useState(true)
  const [formsError, setFormsError] = useState('')
  const [searchInput, setSearchInput] = useState('')
  const [filters, setFilters] = useState(EMPTY_FILTERS)
  const [result, setResult] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [exporting, setExporting] = useState(false)
  const [exportNotice, setExportNotice] = useState('')
  const [exportError, setExportError] = useState('')

  const [detailOpen, setDetailOpen] = useState(false)
  const [detailLoading, setDetailLoading] = useState(false)
  const [detail, setDetail] = useState(null)
  const [detailError, setDetailError] = useState('')

  async function refreshForms() {
    setFormsError('')
    setFormsLoading(true)
    try {
      setForms(await fetchFormsWithRetry())
    } catch (err) {
      setFormsError(errorMessage(err))
    } finally {
      setFormsLoading(false)
    }
  }

  useEffect(() => {
    let active = true

    async function load() {
      setFormsLoading(true)
      setFormsError('')
      try {
        const list = await fetchFormsWithRetry()
        if (active) setForms(list)
      } catch (err) {
        if (active) setFormsError(errorMessage(err))
      } finally {
        if (active) setFormsLoading(false)
      }
    }

    load()
    return () => {
      active = false
    }
  }, [])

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
        const query = {
          search: filters.search,
          from: filters.from,
          to: filters.to,
          minRating: filters.minRating,
          maxRating: filters.maxRating,
          page: filters.page,
          size: PAGE_SIZE,
        }
        const data = filters.formId
          ? await adminApi.formResponses(filters.formId, query)
          : await adminApi.responses(query)
        if (active) setResult(data)
      } catch (err) {
        if (active) {
          setError(errorMessage(err))
          setResult(null)
        }
      } finally {
        if (active) setLoading(false)
      }
    }

    load()
    return () => {
      active = false
    }
  }, [filters])

  function setFilter(field) {
    return (event) => setFilters((current) => ({ ...current, [field]: event.target.value, page: 0 }))
  }

  function resetFilters() {
    setSearchInput('')
    setFilters(EMPTY_FILTERS)
  }

  async function exportPdf() {
    setExportNotice('')
    setExportError('')
    if (filters.from && filters.to && filters.from > filters.to) {
      setExportError('"From" date must be before or equal to "To" date.')
      return
    }
    setExporting(true)
    try {
      const fileName = await adminApi.downloadResponsesReport({
        formId: filters.formId || undefined,
        from: filters.from || undefined,
        to: filters.to || undefined,
        search: filters.search || undefined,
        minRating: filters.minRating || undefined,
        maxRating: filters.maxRating || undefined,
      })
      setExportNotice(`PDF downloaded: ${fileName}`)
    } catch (err) {
      setExportError(errorMessage(err))
    } finally {
      setExporting(false)
    }
  }

  async function openDetail(responseId) {
    setDetailOpen(true)
    setDetailLoading(true)
    setDetail(null)
    setDetailError('')
    try {
      const data = await adminApi.response(responseId)
      setDetail(data)
    } catch (err) {
      setDetailError(errorMessage(err))
    } finally {
      setDetailLoading(false)
    }
  }

  return (
    <div>
      <div className="page-head">
        <div>
          <h1>Feedback responses</h1>
          <p className="page-sub">Search, filter and read every response submitted for your college's forms.</p>
        </div>
        <button type="button" className="btn btn-primary" onClick={exportPdf} disabled={exporting || loading}>
          {exporting ? 'Preparing PDF…' : 'Export PDF'}
        </button>
      </div>

      <Alert type="success">{exportNotice}</Alert>
      <Alert type="error">{exportError}</Alert>
      <Alert type="error">{error}</Alert>

      {formsError ? (
        <Alert type="error">
          Could not load the form list for the Form filter. {formsError}{' '}
          <button type="button" className="btn btn-secondary btn-sm" onClick={refreshForms}>
            Retry
          </button>
        </Alert>
      ) : null}

      <div className="toolbar">
        <label className="filter-field wide">
          Search respondent
          <input
            className="control"
            type="search"
            placeholder="Name or email"
            value={searchInput}
            onChange={(event) => setSearchInput(event.target.value)}
          />
        </label>
        <label className="filter-field">
          Form
          <select
            className="control"
            value={filters.formId}
            onChange={setFilter('formId')}
            disabled={formsLoading && forms.length === 0}
          >
            <option value="">{formsLoading && forms.length === 0 ? 'Loading forms…' : 'All forms'}</option>
            {forms.map((item) => (
              <option key={item.id} value={item.id}>
                {item.title}
              </option>
            ))}
          </select>
        </label>
        <label className="filter-field narrow">
          From
          <input className="control" type="date" value={filters.from} onChange={setFilter('from')} max={filters.to || undefined} />
        </label>
        <label className="filter-field narrow">
          To
          <input className="control" type="date" value={filters.to} onChange={setFilter('to')} min={filters.from || undefined} />
        </label>
        <label className="filter-field narrow">
          Min rating
          <select className="control" value={filters.minRating} onChange={setFilter('minRating')}>
            <option value="">Any</option>
            {RATINGS.map((rating) => (
              <option key={rating} value={rating}>
                {rating}+
              </option>
            ))}
          </select>
        </label>
        <label className="filter-field narrow">
          Max rating
          <select className="control" value={filters.maxRating} onChange={setFilter('maxRating')}>
            <option value="">Any</option>
            {RATINGS.map((rating) => (
              <option key={rating} value={rating}>
                {rating}
              </option>
            ))}
          </select>
        </label>
        <button type="button" className="btn btn-secondary" onClick={resetFilters}>
          Reset
        </button>
      </div>

      <div className="card">
        {loading && !result ? (
          <Loading />
        ) : result && result.content.length === 0 ? (
          <div className="empty">No feedback responses match these filters.</div>
        ) : result ? (
          <>
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr>
                    <th>Submitted</th>
                    <th>Form</th>
                    <th>Respondent</th>
                    <th>Average rating</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {result.content.map((response) => (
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
                      <td>
                        <button
                          type="button"
                          className="btn btn-primary btn-sm"
                          onClick={() => openDetail(response.id)}
                        >
                          View details
                        </button>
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

      {detailOpen && (
        <Modal title="Response details" onClose={() => setDetailOpen(false)} size="lg" footer={
          <button type="button" className="btn btn-secondary" onClick={() => setDetailOpen(false)}>
            Close
          </button>
        }>
          {detailLoading && <Loading label="Loading response…" />}
          {!detailLoading && detailError && <Alert type="error">{detailError}</Alert>}
          {!detailLoading && detail && (
            <>
              <div className="meta-grid">
                <div className="meta-item">
                  <span>Form</span>
                  <strong>{detail.formTitle || '—'}</strong>
                </div>
                <div className="meta-item">
                  <span>Respondent</span>
                  <strong>{detail.anonymous ? 'Anonymous' : detail.respondentName || '—'}</strong>
                </div>
                <div className="meta-item">
                  <span>Email</span>
                  <strong>{detail.anonymous ? '—' : detail.respondentEmail || '—'}</strong>
                </div>
                <div className="meta-item">
                  <span>Submitted</span>
                  <strong>{formatDateTime(detail.submittedAt)}</strong>
                </div>
                <div className="meta-item">
                  <span>Average rating</span>
                  <strong>
                    {detail.averageRating !== null && detail.averageRating !== undefined
                      ? `${formatRating(detail.averageRating)} / 5`
                      : '—'}
                  </strong>
                </div>
                <div className="meta-item">
                  <span>Response ID</span>
                  <strong className="mono">{detail.id}</strong>
                </div>
              </div>

              <h4 className="card-title" style={{ fontSize: 14, marginBottom: 10 }}>
                Question-wise answers
              </h4>

              {detail.answers?.length ? (
                <div className="detail-list">
                  {detail.answers.map((answer, index) => (
                    <div className="detail-item" key={answer.questionId}>
                      <p className="detail-q">
                        {index + 1}. {answer.questionText}
                      </p>
                      <p className="detail-a">
                        {answer.answerText !== null && answer.answerText !== undefined && answer.answerText !== ''
                          ? answer.answerText
                          : answer.numericValue !== null && answer.numericValue !== undefined
                            ? answer.numericValue
                            : '—'}
                      </p>
                      {answer.ratingValue !== null && answer.ratingValue !== undefined ? (
                        <div className="btn-row" style={{ marginTop: 6 }}>
                          <span className="stars-inline" aria-hidden="true">
                            ★
                          </span>
                          <span className="small muted">Normalized rating: {answer.ratingValue} / 5</span>
                        </div>
                      ) : null}
                    </div>
                  ))}
                </div>
              ) : (
                <div className="empty">This response does not contain any answers.</div>
              )}
            </>
          )}
        </Modal>
      )}
    </div>
  )
}
