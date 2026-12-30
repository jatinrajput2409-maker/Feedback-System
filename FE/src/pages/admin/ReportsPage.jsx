import { useEffect, useState } from 'react'
import Alert from '../../components/Alert'
import Loading from '../../components/Loading'
import { adminApi } from '../../lib/api'
import { errorMessage, formatDateTime, formatRating } from '../../lib/format'

function answerText(answer) {
  if (answer.answerText !== null && answer.answerText !== undefined && String(answer.answerText).trim() !== '') {
    return String(answer.answerText)
  }
  if (answer.numericValue !== null && answer.numericValue !== undefined) {
    return String(answer.numericValue)
  }
  if (answer.ratingValue !== null && answer.ratingValue !== undefined) {
    return `${formatRating(answer.ratingValue)} / 5`
  }
  return '—'
}

function ReportPreviewTable({ responses, emptyText }) {
  if (!responses.length) {
    return <div className="empty">{emptyText}</div>
  }
  return (
    <div className="table-wrap report-preview">
      <table className="table">
        <thead>
          <tr>
            <th>#</th>
            <th>Submitted</th>
            <th>Form</th>
            <th>Respondent</th>
            <th>Email</th>
            <th>Rating</th>
            <th>Answers</th>
          </tr>
        </thead>
        <tbody>
          {responses.map((response, index) => (
            <tr key={response.id}>
              <td>{index + 1}</td>
              <td className="nowrap small muted">{formatDateTime(response.submittedAt)}</td>
              <td>{response.formTitle || '—'}</td>
              <td>
                {response.anonymous ? (
                  <span className="tag">Anonymous</span>
                ) : (
                  response.respondentName || '—'
                )}
              </td>
              <td>{response.anonymous ? '—' : response.respondentEmail || '—'}</td>
              <td className="nowrap">
                {response.averageRating !== null && response.averageRating !== undefined
                  ? `${formatRating(response.averageRating)} / 5`
                  : 'Not rated'}
              </td>
              <td className="report-answers">
                {response.answers?.length ? (
                  response.answers.map((answer, answerIndex) => (
                    <div key={`${answer.questionId}-${answerIndex}`}>
                      {answerIndex + 1}. {answer.questionText}: {answerText(answer)}
                    </div>
                  ))
                ) : (
                  <span className="muted">No answers stored.</span>
                )}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

export default function ReportsPage() {
  const [forms, setForms] = useState([])
  const [formReportId, setFormReportId] = useState('')
  const [responsesFormId, setResponsesFormId] = useState('')
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')
  const [busy, setBusy] = useState('')
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  const dateRangeInvalid = Boolean(from && to && from > to)

  useEffect(() => {
    let active = true
    adminApi
      .forms({ size: 100, sort: 'createdAt', direction: 'desc' })
      .then((data) => {
        if (active) setForms(data?.content || [])
      })
      .catch(() => {})
    return () => {
      active = false
    }
  }, [])

  const [formPreview, setFormPreview] = useState({ responses: [], loading: false, error: '' })
  const [responsesPreview, setResponsesPreview] = useState({ responses: [], loading: false, error: '' })

  useEffect(() => {
    let active = true

    async function load() {
      if (!formReportId) {
        setFormPreview({ responses: [], loading: false, error: '' })
        return
      }
      setFormPreview((current) => ({ ...current, loading: true, error: '' }))
      try {
        const data = await adminApi.previewFormReport(formReportId)
        if (active) setFormPreview({ responses: data || [], loading: false, error: '' })
      } catch (err) {
        if (active) setFormPreview({ responses: [], loading: false, error: errorMessage(err) })
      }
    }

    load()
    return () => {
      active = false
    }
  }, [formReportId])

  useEffect(() => {
    let active = true

    async function load() {
      if (dateRangeInvalid) {
        setResponsesPreview({ responses: [], loading: false, error: '' })
        return
      }
      setResponsesPreview((current) => ({ ...current, loading: true, error: '' }))
      try {
        const data = await adminApi.previewResponsesReport({
          formId: responsesFormId || undefined,
          from: from || undefined,
          to: to || undefined,
        })
        if (active) setResponsesPreview({ responses: data || [], loading: false, error: '' })
      } catch (err) {
        if (active) setResponsesPreview({ responses: [], loading: false, error: errorMessage(err) })
      }
    }

    load()
    return () => {
      active = false
    }
  }, [responsesFormId, from, to, dateRangeInvalid])

  async function downloadFormReport() {
    setError('')
    setNotice('')
    if (!formReportId) {
      setError('Select a feedback form first.')
      return
    }
    setBusy('form')
    try {
      const fileName = await adminApi.downloadFormReport(formReportId)
      setNotice(`Report downloaded: ${fileName}`)
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setBusy('')
    }
  }

  async function downloadResponsesReport() {
    setError('')
    setNotice('')
    if (dateRangeInvalid) {
      setError('"From" date must be before or equal to "To" date.')
      return
    }
    setBusy('responses')
    try {
      const fileName = await adminApi.downloadResponsesReport({
        formId: responsesFormId || undefined,
        from: from || undefined,
        to: to || undefined,
      })
      setNotice(`Report downloaded: ${fileName}`)
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setBusy('')
    }
  }

  return (
    <div>
      <div className="page-head">
        <div>
          <h1>PDF reports</h1>
          <p className="page-sub">Download formatted PDF reports with summary statistics, rating distribution, and feedback details.</p>
        </div>
      </div>

      <Alert type="success">{notice}</Alert>
      <Alert type="error">{error}</Alert>

      <div className="grid-2 equal">
        <section className="card">
          <div className="card-head">
            <div>
              <h2 className="card-title">Feedback form report</h2>
              <p className="card-sub">Complete report for one feedback form with all responses and question-wise answers.</p>
            </div>
          </div>

          <label className="field">
            <span className="label-text">Feedback form</span>
            <select className="control" value={formReportId} onChange={(event) => setFormReportId(event.target.value)}>
              <option value="">Select a feedback form</option>
              {forms.map((item) => (
                <option key={item.id} value={item.id}>
                  {item.title}
                </option>
              ))}
            </select>
          </label>

          <button type="button" className="btn btn-primary" onClick={downloadFormReport} disabled={busy !== '' || forms.length === 0}>
            {busy === 'form' ? 'Preparing PDF…' : 'Download form PDF report'}
          </button>

          <div className="preview-head">
            <h3 className="card-title">Preview (all entries)</h3>
            <span className="hint">Same rows and columns that go into the PDF.</span>
          </div>
          {!formReportId ? (
            <div className="empty">Select a feedback form to see its report data.</div>
          ) : formPreview.loading ? (
            <Loading label="Loading preview…" />
          ) : formPreview.error ? (
            <Alert type="error">{formPreview.error}</Alert>
          ) : (
            <ReportPreviewTable responses={formPreview.responses} emptyText="No responses have been submitted yet." />
          )}
        </section>

        <section className="card">
          <div className="card-head">
            <div>
              <h2 className="card-title">Responses report</h2>
              <p className="card-sub">Responses for one form or all forms, optionally limited to a date range.</p>
            </div>
          </div>

          <label className="field">
            <span className="label-text">Feedback form</span>
            <select className="control" value={responsesFormId} onChange={(event) => setResponsesFormId(event.target.value)}>
              <option value="">All feedback forms</option>
              {forms.map((item) => (
                <option key={item.id} value={item.id}>
                  {item.title}
                </option>
              ))}
            </select>
          </label>

          <div className="field-row">
            <label className="field">
              <span className="label-text">From date</span>
              <input className="control" type="date" value={from} onChange={(event) => setFrom(event.target.value)} />
            </label>
            <label className="field">
              <span className="label-text">To date</span>
              <input className="control" type="date" value={to} onChange={(event) => setTo(event.target.value)} />
            </label>
          </div>

          <button type="button" className="btn btn-primary" onClick={downloadResponsesReport} disabled={busy !== ''}>
            {busy === 'responses' ? 'Preparing PDF…' : 'Download responses PDF report'}
          </button>

          <div className="preview-head">
            <h3 className="card-title">Preview (all entries)</h3>
            <span className="hint">Same rows and columns that go into the PDF.</span>
          </div>
          {dateRangeInvalid ? (
            <Alert type="error">"From" date must be before or equal to "To" date.</Alert>
          ) : responsesPreview.loading ? (
            <Loading label="Loading preview…" />
          ) : responsesPreview.error ? (
            <Alert type="error">{responsesPreview.error}</Alert>
          ) : (
            <ReportPreviewTable responses={responsesPreview.responses} emptyText="No feedback responses match these filters." />
          )}
        </section>
      </div>

      <section className="card" style={{ marginTop: 16 }}>
        <h2 className="card-title">What the PDF reports include</h2>
        <ul className="muted small" style={{ margin: '10px 0 0', paddingLeft: 18, lineHeight: 1.8 }}>
          <li>College name and logo (when a logo URL is configured)</li>
          <li>Feedback form title and report generation date</li>
          <li>Total responses, average rating and rating distribution</li>
          <li>One table with all responses: submitted date, form, respondent, email, rating and all answers</li>
          <li>Page numbering and print-ready A4 formatting</li>
        </ul>
      </section>
    </div>
  )
}
