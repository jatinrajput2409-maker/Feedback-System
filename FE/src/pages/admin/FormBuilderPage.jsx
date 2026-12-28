import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import Alert from '../../components/Alert'
import Loading from '../../components/Loading'
import StatusBadge from '../../components/StatusBadge'
import QuestionEditorModal from './QuestionEditorModal'
import FieldIcon from './FieldIcon'
import { FIELD_META, FIELD_TYPES } from './fieldTypes'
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
      return `Length ${question.minLength ?? 0}–${question.maxLength ?? '—'}${question.validationPattern ? ' · custom format' : ''}`
    case 'STAR_RATING':
    case 'NUMBER_RATING':
      return `Scale ${question.minValue ?? (question.questionType === 'STAR_RATING' ? 1 : 0)}–${question.maxValue ?? (question.questionType === 'STAR_RATING' ? 5 : 10)}`
    case 'CHECKBOX':
      return `Select ${question.minSelections ?? 0}–${question.maxSelections ?? question.options?.length ?? 0}`
    default:
      return null
  }
}

const STARTER_FIELDS = [
  { questionText: 'Your name', questionType: 'SHORT_TEXT', required: true },
  { questionText: 'Your email address', questionType: 'EMAIL', required: true },
  { questionText: 'Date', questionType: 'DATE', required: false },
  { questionText: 'Rate your overall experience', questionType: 'STAR_RATING', required: true, minValue: 1, maxValue: 5 },
  { questionText: 'Rate the teaching quality', questionType: 'NUMBER_RATING', required: true, minValue: 1, maxValue: 10 },
  { questionText: 'Would you recommend this college?', questionType: 'YES_NO', required: true },
  { questionText: 'Choose your primary role', questionType: 'MULTIPLE_CHOICE', required: true, options: [{ optionText: 'Student' }, { optionText: 'Parent' }, { optionText: 'Faculty' }] },
  { questionText: 'Which facilities do you use?', questionType: 'CHECKBOX', required: false, options: [{ optionText: 'Library' }, { optionText: 'Laboratory' }, { optionText: 'Sports' }, { optionText: 'Transport' }] },
  { questionText: 'Select your department', questionType: 'DROPDOWN', required: true, options: [{ optionText: 'Science' }, { optionText: 'Commerce' }, { optionText: 'Arts' }] },
  { questionText: 'Share your detailed feedback or suggestions', questionType: 'LONG_TEXT', required: false },
]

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

  async function addAllTypes() {
    const confirmed = window.confirm(
      'Add 10 starter fields (one of each type) to this form? You can edit or delete any of them after.',
    )
    if (!confirmed) return
    setError('')
    setNotice('')
    setBusy('add-all')
    try {
      for (const field of STARTER_FIELDS) {
        await adminApi.addQuestion(formId, field)
      }
      await reloadForm('10 starter fields added. Edit them to match your form.')
      document.getElementById('form-fields')?.scrollIntoView({ behavior: 'smooth', block: 'start' })
    } catch (err) {
      setError(errorMessage(err))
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
    <div className="fb-page">
      <Link className="back-link" to="/admin/forms">
        ← All forms
      </Link>

      <div className="fb-top">
        <div className="fb-top-main">
          <div className="fb-top-title">
            <h1>{form.title}</h1>
            <StatusBadge status={form.status} />
          </div>
          <div className="fb-top-meta">
            <span>
              <strong>{questions.length}</strong> field{questions.length === 1 ? '' : 's'}
            </span>
            <span className="dot" aria-hidden="true" />
            <span>
              <strong>{form.responseCount}</strong> response{form.responseCount === 1 ? '' : 's'}
            </span>
            <span className="dot" aria-hidden="true" />
            <span>Created {formatDateTime(form.createdAt)}</span>
          </div>
        </div>
        <div className="fb-top-actions">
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
          <button
            type="button"
            className="btn btn-danger btn-ghost-danger"
            onClick={handleDeleteForm}
            disabled={busy !== ''}
          >
            Delete
          </button>
        </div>
      </div>

      <Alert type="success">{notice}</Alert>
      <Alert type="error">{error}</Alert>

      <div className="builder-grid">
        <div className="builder-main">
          <section className="card fb-fields-card" id="form-fields">
            <div className="card-head">
              <div>
                <h2 className="card-title">Form fields</h2>
                <p className="card-sub">
                  Pick a field type to add it. Arrange the order, edit labels and decide which fields are mandatory.
                </p>
              </div>
              <button type="button" className="btn btn-primary" onClick={() => setQuestionModal({})}>
                + Add field
              </button>
            </div>

            <div className="palette-wrap">
              <div className="palette-head">
                <div>
                  <strong>All field types</strong>
                  <span>Click any type to add it to the form.</span>
                </div>
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={addAllTypes}
                  disabled={busy !== ''}
                >
                  {busy === 'add-all' ? 'Adding 10 fields…' : '+ Add all 10 types at once'}
                </button>
              </div>
              <div className="field-palette">
                {FIELD_TYPES.map((type) => (
                  <button
                    key={type}
                    type="button"
                    className="palette-item"
                    onClick={() => setQuestionModal({ initialType: type })}
                  >
                    <span className="palette-icon">
                      <FieldIcon type={type} size={18} />
                    </span>
                    <span className="palette-text">
                      <strong>{QUESTION_TYPE_LABELS[type] || FIELD_META[type]?.label}</strong>
                      <small>{FIELD_META[type]?.desc}</small>
                    </span>
                    <span className="palette-plus" aria-hidden="true">
                      +
                    </span>
                  </button>
                ))}
              </div>
            </div>

            {questions.length === 0 ? (
              <div className="empty fb-empty">
                <strong>No fields yet</strong>
                <span>Click a field type above or use “+ Add field” to start building your form.</span>
              </div>
            ) : (
              <div className="fb-field-list">
                {questions.map((question, index) => {
                  const constraints = constraintText(question)
                  return (
                    <article
                      className={`fb-field ${question.required ? 'is-required' : ''}`}
                      key={question.id}
                    >
                      <div className="fb-field-head">
                        <span className="fb-field-index">{index + 1}</span>
                        <div className="fb-field-title-wrap">
                          <p className="fb-field-title">{question.questionText}</p>
                          <div className="fb-field-meta">
                            <span className="fb-type-chip">
                              <FieldIcon type={question.questionType} size={13} />
                              {QUESTION_TYPE_LABELS[question.questionType] || question.questionType}
                            </span>
                            {question.required ? (
                              <span className="pill pill-required">Required</span>
                            ) : (
                              <span className="pill pill-optional">Optional</span>
                            )}
                            {constraints ? <span className="fb-constraint">{constraints}</span> : null}
                          </div>
                        </div>
                        <div className="fb-field-move">
                          <button
                            type="button"
                            className="icon-btn"
                            title="Move up"
                            aria-label={`Move field ${index + 1} up`}
                            disabled={index === 0 || busy !== ''}
                            onClick={() => moveQuestion(question, -1)}
                          >
                            ↑
                          </button>
                          <button
                            type="button"
                            className="icon-btn"
                            title="Move down"
                            aria-label={`Move field ${index + 1} down`}
                            disabled={index === questions.length - 1 || busy !== ''}
                            onClick={() => moveQuestion(question, 1)}
                          >
                            ↓
                          </button>
                        </div>
                      </div>

                      {question.helpText ? <p className="fb-field-help">{question.helpText}</p> : null}

                      {question.options?.length ? (
                        <div className="fb-option-chips">
                          {question.options.map((option) => (
                            <span className="fb-chip" key={option.id || option.optionText}>
                              {option.optionText}
                            </span>
                          ))}
                        </div>
                      ) : null}

                      <div className="fb-field-foot">
                        <button
                          type="button"
                          className="btn btn-secondary btn-sm"
                          disabled={busy !== ''}
                          onClick={() => setQuestionModal({ question })}
                        >
                          Edit field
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
                    </article>
                  )
                })}
              </div>
            )}
          </section>
        </div>

        <aside className="builder-side">
          <section className="card fb-side-card">
            <div className="card-head">
              <div>
                <h2 className="card-title">Publish &amp; share</h2>
                <p className="card-sub">
                  {link?.publiclyAccessible
                    ? 'Live. Anyone with the link or QR code can submit feedback.'
                    : 'Not public yet. Publish the form and make sure your college is active.'}
                </p>
              </div>
              <span className={`status ${link?.publiclyAccessible ? 'status-ok' : 'status-muted'}`}>
                {link?.publiclyAccessible ? 'LIVE' : 'NOT PUBLIC'}
              </span>
            </div>

            <div className="fb-public-box">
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
              <div className="btn-row">
                <a className="btn btn-secondary btn-sm" href={publicUrl} target="_blank" rel="noreferrer">
                  Open form ↗
                </a>
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={handleDownloadQr}
                  disabled={busy !== ''}
                >
                  {busy === 'qr' ? 'Preparing…' : 'Download QR'}
                </button>
              </div>
            </div>

            <div className="qr-preview fb-qr">
              {qrUrl ? (
                <img src={qrUrl} alt={`QR code that opens ${form.title}`} />
              ) : (
                <div className="small muted" style={{ padding: '40px 8px', textAlign: 'center' }}>
                  {qrError || 'Loading QR code…'}
                </div>
              )}
              <span className="small muted">Scan to open form</span>
            </div>
          </section>

          <section className="card fb-side-card">
            <div className="card-head">
              <div>
                <h2 className="card-title">Form settings</h2>
                <p className="card-sub">Shown to respondents on the public form.</p>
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
                  onChange={(event) =>
                    setSettings((current) => ({ ...current, description: event.target.value }))
                  }
                />
              </label>
              <label className="switch-row">
                <span className="switch-text">
                  <strong>Anonymous responses</strong>
                  <small>
                    {settings.allowAnonymous
                      ? 'Name and email are not asked.'
                      : 'Respondents must enter name and email.'}
                  </small>
                </span>
                <span className="switch">
                  <input
                    type="checkbox"
                    checked={settings.allowAnonymous}
                    onChange={(event) =>
                      setSettings((current) => ({ ...current, allowAnonymous: event.target.checked }))
                    }
                  />
                  <span className="switch-track" aria-hidden="true" />
                </span>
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
        </aside>
      </div>

      {questionModal && (
        <QuestionEditorModal
          formId={formId}
          question={questionModal.question || null}
          initialType={questionModal.initialType}
          onClose={() => setQuestionModal(null)}
          onSaved={async (message, keepOpen) => {
            await reloadForm(message)
            if (!keepOpen) setQuestionModal(null)
          }}
        />
      )}
    </div>
  )
}
