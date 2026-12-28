import { useEffect, useState } from 'react'
import Alert from '../../components/Alert'
import { adminApi } from '../../lib/api'
import { errorMessage } from '../../lib/format'

export default function ReportsPage() {
  const [forms, setForms] = useState([])
  const [formReportId, setFormReportId] = useState('')
  const [responsesFormId, setResponsesFormId] = useState('')
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')
  const [busy, setBusy] = useState('')
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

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
    if (from && to && from > to) {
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
        </section>
      </div>

      <section className="card" style={{ marginTop: 16 }}>
        <h2 className="card-title">What the PDF reports include</h2>
        <ul className="muted small" style={{ margin: '10px 0 0', paddingLeft: 18, lineHeight: 1.8 }}>
          <li>College name and logo (when a logo URL is configured)</li>
          <li>Feedback form title and report generation date</li>
          <li>Total responses, average rating and rating distribution</li>
          <li>Individual feedback details with question-wise answers</li>
          <li>Page numbering and print-ready A4 formatting</li>
        </ul>
      </section>
    </div>
  )
}
