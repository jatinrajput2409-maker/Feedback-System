import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import Alert from '../../components/Alert'
import Loading from '../../components/Loading'
import StatusBadge from '../../components/StatusBadge'
import QuestionEditorModal from './QuestionEditorModal'
import { adminApi } from '../../lib/api'
import { FORM_STATUSES, OPTION_TYPES, QUESTION_TYPE_LABELS } from '../../lib/constants'
import { copyToClipboard, errorMessage, formatDateTime } from '../../lib/format'

function toQuestionPayload(question, displayOrder) {
  const type = question.questionType
  const payload = {
    questionText: question.questionText,
    helpText: question.helpText || null,
    questionType: type,
    required: Boolean(question.required),
    displayOrder: displayOrder ?? question.displayOrder,
  }

  if (OPTION_TYPES.includes(type)) {
    payload.options = (question.options || []).map((option) => ({ optionText: option.optionText }))
    if (type === 'CHECKBOX') {
      payload.minSelections = question.minSelections
      payload.maxSelections = question.maxSelections
    }
  } else if (type === 'SHORT_TEXT' || type === 'LONG_TEXT') {
    payload.minLength = question.minLength
    payload.maxLength = question.maxLength
    if (question.validationPattern) payload.validationPattern = question.validationPattern
  } else if (type === 'STAR_RATING' || type === 'NUMBER_RATING') {
    payload.minValue = question.minValue
    payload.maxValue = question.maxValue
  }

  return payload
}

function constraintText(question) {
  switch (question.questionType) {
    case 'SHORT_TEXT':
    case 'LONG_TEXT':
      return `Length: ${question.minLength ?? 0}–${question.maxLength ?? '—'}${question.validationPattern ? ' · custom format' : ''}`
    case 'STAR_RATING':
    case 'NUMBER_RATING':
      return `Range: ${question.minValue ?? '—'}–${question.maxValue ?? '—'}`
    case 'CHECKBOX':
      return `Select ${question.minSelections ?? 0}–${question.maxSelections ?? question.options?.length ?? 0}`
    default:
      return null
  }
}

export default function FormBuilderPage() {
  const { formId } = useParams()
  const navigate = useNavigate()

  const [form, setForm] = useState(null)
  const [link, setLink] = useState(null)
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState('')
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  const [settings, setSettings] = useState({
    title: '',
    description: '',
    allowAnonymous: true,
    successMessage: '',
  })
  const [settingsError, setSettingsError] = useState('')
  const [savingSettings, setSavingSettings] = useState(false)

  const [qrUrl, setQrUrl] = useState('')
  const [qrError, setQrError] = useState('')
  const [copied, setCopied] = useState(false)
  const [busy, setBusy] = useState('')
  const [questionModal, setQuestionModal] = useState(null)

  const applyForm = useCallback((detail, publicLink, syncSettings) => {
    setForm(detail)
    setLink(publicLink)
    if (syncSettings) {
      setSettings({
        title: detail.title || '',
        description: detail.description || '',
        allowAnonymous: Boolean(detail.allowAnonymous),
        successMessage: detail.successMessage || '',
      })
    }
  }, [])

  useEffect(() => {
    let active = true

    async function load() {
      setLoading(true)
      setLoadError('')
      try {
        const [detail, publicLink] = await Promise.all([adminApi.form(formId), adminApi.publicLink(formId)])
        if (!active) return
        applyForm(detail, publicLink, true)
      } catch (err) {
        if (active) setLoadError(err.status === 404 ? 'Feedback form not found.' : errorMessage(err))
      } finally {
        if (active) setLoading(false)
      }
    }

    load()
    return () => {
      active = false
    }
  }, [formId, applyForm])

  useEffect(() => {
    let active = true
    let objectUrl = ''

    adminApi
      .fetchQrUrl(formId)
      .then((url) => {
        if (!active) {
          URL.revokeObjectURL(url)
          return
        }
        objectUrl = url
        setQrUrl(url)
      })
      .catch((err) => {
        if (active) setQrError(errorMessage(err))
      })

    return () => {
      active = false
      if (objectUrl) URL.revokeObjectURL(objectUrl)
    }
  }, [formId])

  async function reloadForm(message) {
    try {
      const [detail, publicLink] = await Promise.all([adminApi.form(formId), adminApi.publicLink(formId)])
      applyForm(detail, publicLink, false)
      if (message) setNotice(message)
    } catch (err) {
      setError(errorMessage(err))
    }
  }

  async function saveSettings(event) {
    event.preventDefault()
    setSettingsError('')
    setError('')
    setNotice('')
    if (!settings.title.trim()) {
      setSettingsError('Form title is required.')
      return
    }
    setSavingSettings(true)
    try {
      const updated = await adminApi.updateForm(formId, {
        title: settings.title.trim(),
        description: settings.description.trim() || null,
        allowAnonymous: settings.allowAnonymous,
        successMessage: settings.successMessage.trim() || null,
      })
      applyForm(updated, link, true)
      setNotice('Form settings saved.')
    } catch (err) {
      setSettingsError(errorMessage(err))
    } finally {
      setSavingSettings(false)
    }
  }

  async function changeStatus(status) {
    if (!form || status === form.status) return
    setError('')
    setNotice('')
    setBusy('status')
    try {
      await adminApi.updateFormStatus(formId, status)
      await reloadForm(`Form status changed to ${status}.`)
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setBusy('')
    }
  }

  async function togglePublish() {
    if (!form) return
    const publish = form.status !== 'PUBLISHED'
    setError('')
    setNotice('')
    setBusy('publish')
    try {
      await adminApi.publishForm(formId, publish)
      await reloadForm(
        publish ? 'Feedback form published successfully.' : 'Feedback form unpublished. It is now a draft.',
      )
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setBusy('')
    }
  }

  async function handleCopy() {
    const url = link?.publicUrl || form?.publicUrl
    if (!url) return
    const ok = await copyToClipboard(url)
    if (ok) {
      setCopied(true)
      window.setTimeout(() => setCopied(false), 1800)
    } else {
      setError('Could not copy the public link. Select the URL and copy it manually.')
    }
  }

  async function handleDownloadQr() {
    setError('')
    setBusy('qr')
    try {
      const fileName = await adminApi.downloadQr(formId)
      setNotice(`QR code downloaded: ${fileName}`)
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setBusy('')
    }
  }

  async function handleDeleteQuestion(question) {
    const confirmed = window.confirm(
      'Delete this question? Answers already submitted for this question will also be removed.',
    )
    if (!confirmed) return
    setError('')
    setNotice('')
    setBusy(`question-${question.id}`)
    try {
      await adminApi.deleteQuestion(question.id)
      await reloadForm('Question deleted successfully.')
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setBusy('')
    }
  }

  async function moveQuestion(question, direction) {
    const questions = form?.questions || []
    const index = questions.findIndex((item) => item.id === question.id)
    const neighbourIndex = index + direction
    if (index < 0 || neighbourIndex < 0 || neighbourIndex >= questions.length) return
    const neighbour = questions[neighbourIndex]

    setError('')
    setNotice('')
    setBusy(`order-${question.id}`)
    try {
      await adminApi.updateQuestion(question.id, toQuestionPayload(question, neighbour.displayOrder))
      await adminApi.updateQuestion(neighbour.id, toQuestionPayload(neighbour, question.displayOrder))
      await reloadForm()
    } catch (err) {
      setError(errorMessage(err))
      await reloadForm()
    } finally {
      setBusy('')
    }
  }

  async function handleDeleteForm() {
    const confirmed = window.confirm('Delete this feedback form? Its public link and QR code will stop working.')
    if (!confirmed) return
    setError('')
    setBusy('delete')
    try {
      await adminApi.deleteForm(formId)
      navigate('/admin/forms', { replace: true })
    } catch (err) {
      setError(errorMessage(err))
      setBusy('')
    }
  }

  if (loading) {
    return (
      <div className="card">
        <Loading label="Loading feedback form…" />
      </div>
    )
  }

  if (loadError || !form) {
    return (
      <div>
        <Link className="back-link" to="/admin/forms">
          ← All forms
        </Link>
        <div className="card" style={{ marginTop: 12 }}>
          <Alert type="error">{loadError || 'Feedback form not found.'}</Alert>
          <Link className="btn btn-secondary" to="/admin/forms">
            Back to feedback forms
          </Link>
        </div>
      </div>
    )
  }

  const isPublished = form.status === 'PUBLISHED'
  const publicUrl = link?.publicUrl || form.publicUrl
  const questions = form.questions || []

  return (
    <div>
      <Link className="back-link" to="/admin/forms">
        ← All forms
      </Link>

      <div className="builder-head">
        <div>
          <h1>
            {form.title} <StatusBadge status={form.status} />
          </h1>
          <p className="page-sub">
            {questions.length} question{questions.length === 1 ? '' : 's'} · {form.responseCount} response
            {form.responseCount === 1 ? '' : 's'} · Created {formatDateTime(form.createdAt)}
          </p>
        </div>
        <div className="btn-row">
          <select
            className="control"
            style={{ width: 'auto' }}
            value={form.status}
            onChange={(event) => changeStatus(event.target.value)}
            disabled={busy !== ''}
            aria-label="Form status"
          >
            {FORM_STATUSES.map((status) => (
              <option key={status} value={status}>
                {status}
              </option>
            ))}
          </select>
          {form.status !== 'ARCHIVED' && (
            <button type="button" className="btn btn-primary" onClick={togglePublish} disabled={busy !== ''}>
              {busy === 'publish' ? 'Working…' : isPublished ? 'Unpublish' : 'Publish form'}
            </button>
          )}
          <button type="button" className="btn btn-danger" onClick={handleDeleteForm} disabled={busy !== ''}>
            Delete form
          </button>
        </div>
      </div>

      <Alert type="success">{notice}</Alert>
      <Alert type="error">{error}</Alert>

      <div className="stack">
        <section className="card">
          <div className="card-head">
            <div>
              <h2 className="card-title">Public link &amp; QR code</h2>
              <p className="card-sub">
                {link?.publiclyAccessible
                  ? 'This form is live. Anyone with the link or QR code can submit feedback.'
                  : 'This form is not publicly accessible yet. Publish it (and make sure your college is active) to accept feedback.'}
              </p>
            </div>
            <span className={`status ${link?.publiclyAccessible ? 'status-ok' : 'status-muted'}`}>
              {link?.publiclyAccessible ? 'LIVE' : 'NOT PUBLIC'}
            </span>
          </div>

          <div className="share-box">
            <div>
              <div className="field">
                <span className="label-text">Public feedback URL</span>
                <div className="url-row">
                  <input
                    className="control"
                    readOnly
                    value={publicUrl}
                    onFocus={(event) => event.target.select()}
                    aria-label="Public feedback URL"
                  />
                  <button type="button" className="btn btn-secondary" onClick={handleCopy}>
                    {copied ? 'Copied!' : 'Copy'}
                  </button>
                </div>
                <span className="hint">
                  Share this link or the QR code. The token in the URL is unique to this form.
                </span>
              </div>
              <div className="btn-row">
                <a className="btn btn-secondary btn-sm" href={publicUrl} target="_blank" rel="noreferrer">
                  Open public form ↗
                </a>
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={handleDownloadQr}
                  disabled={busy !== ''}
                >
                  {busy === 'qr' ? 'Preparing…' : 'Download QR (PNG)'}
                </button>
              </div>
            </div>

            <div className="qr-preview">
              {qrUrl ? (
                <img src={qrUrl} alt={`QR code that opens ${form.title}`} />
              ) : (
                <div className="small muted" style={{ padding: '48px 8px', textAlign: 'center' }}>
                  {qrError || 'Loading QR code…'}
                </div>
              )}
              <span className="small muted">Scan to open form</span>
            </div>
          </div>
        </section>

        <section className="card">
          <div className="card-head">
            <div>
              <h2 className="card-title">Questions</h2>
              <p className="card-sub">
                {questions.length
                  ? 'Questions appear on the public form in this order. Use the arrows to reorder them.'
                  : 'No questions yet. Add at least one question before publishing.'}
              </p>
            </div>
            <button type="button" className="btn btn-primary" onClick={() => setQuestionModal({})}>
              + Add question
            </button>
          </div>

          {questions.length === 0 ? (
            <div className="empty">No questions yet. Click “Add question” to build your form.</div>
          ) : (
            questions.map((question, index) => {
              const constraints = constraintText(question)
              return (
                <div className="q-card" key={question.id}>
                  <span className="q-order">{index + 1}</span>
                  <div className="q-card-main">
                    <p className="q-card-title">{question.questionText}</p>
                    <div className="q-meta">
                      <span className="tag">{QUESTION_TYPE_LABELS[question.questionType] || question.questionType}</span>
                      {question.required ? (
                        <span className="status status-warn">Required</span>
                      ) : (
                        <span className="status status-muted">Optional</span>
                      )}
                      <span className="small muted">Order {question.displayOrder}</span>
                      {constraints ? <span className="small muted">{constraints}</span> : null}
                    </div>
                    {question.options?.length ? (
                      <p className="q-options-line">
                        Options: {question.options.map((option) => option.optionText).join(' · ')}
                      </p>
                    ) : null}
                  </div>
                  <div className="q-card-actions">
                    <button
                      type="button"
                      className="icon-btn"
                      title="Move up"
                      aria-label={`Move question ${index + 1} up`}
                      disabled={index === 0 || busy !== ''}
                      onClick={() => moveQuestion(question, -1)}
                    >
                      ↑
                    </button>
                    <button
                      type="button"
                      className="icon-btn"
                      title="Move down"
                      aria-label={`Move question ${index + 1} down`}
                      disabled={index === questions.length - 1 || busy !== ''}
                      onClick={() => moveQuestion(question, 1)}
                    >
                      ↓
                    </button>
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      disabled={busy !== ''}
                      onClick={() => setQuestionModal({ question })}
                    >
                      Edit
                    </button>
                    <button
                      type="button"
                      className="btn btn-danger btn-sm"
                      disabled={busy !== ''}
                      onClick={() => handleDeleteQuestion(question)}
                    >
                      Delete
                    </button>
                  </div>
                </div>
              )
            })
          )}
        </section>

        <section className="card">
          <div className="card-head">
            <div>
              <h2 className="card-title">Form settings</h2>
              <p className="card-sub">Title, description, identity setting and success message shown to the public.</p>
            </div>
          </div>

          <Alert type="error">{settingsError}</Alert>

          <form onSubmit={saveSettings} noValidate>
            <label className="field">
              <span className="label-text">Form title *</span>
              <input
                className="control"
                value={settings.title}
                maxLength={150}
                onChange={(event) => setSettings((current) => ({ ...current, title: event.target.value }))}
                required
              />
            </label>
            <label className="field">
              <span className="label-text">Description</span>
              <textarea
                className="control"
                rows="3"
                value={settings.description}
                maxLength={4000}
                onChange={(event) => setSettings((current) => ({ ...current, description: event.target.value }))}
              />
            </label>
            <label className="check">
              <input
                type="checkbox"
                checked={settings.allowAnonymous}
                onChange={(event) =>
                  setSettings((current) => ({ ...current, allowAnonymous: event.target.checked }))
                }
              />
              Allow anonymous responses (do not ask for name and email)
            </label>
            <label className="field">
              <span className="label-text">Success message</span>
              <input
                className="control"
                value={settings.successMessage}
                maxLength={500}
                onChange={(event) =>
                  setSettings((current) => ({ ...current, successMessage: event.target.value }))
                }
              />
            </label>
            <div className="btn-row">
              <button type="submit" className="btn btn-primary" disabled={savingSettings}>
                {savingSettings ? 'Saving…' : 'Save settings'}
              </button>
            </div>
          </form>
        </section>
      </div>

      {questionModal && (
        <QuestionEditorModal
          formId={formId}
          question={questionModal.question || null}
          onClose={() => setQuestionModal(null)}
          onSaved={async (message) => {
            setQuestionModal(null)
            await reloadForm(message)
          }}
        />
      )}
    </div>
  )
}
