import { useEffect, useState } from 'react'
import { useParams } from 'react-router-dom'
import Alert from '../../components/Alert'
import Loading from '../../components/Loading'
import { publicApi } from '../../lib/api'
import { errorMessage } from '../../lib/format'
import QuestionField from './QuestionField'

const EMAIL_PATTERN = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/

function isBlank(value) {
  if (value === undefined || value === null) return true
  if (Array.isArray(value)) return value.length === 0
  return String(value).trim() === ''
}

function validateSubmission(form, values, respondentName, respondentEmail) {
  const errors = {}
  const questions = form.questions || []

  questions.forEach((question) => {
    const value = values[question.id]
    const blank = isBlank(value)
    const label = question.questionText

    if (blank) {
      if (question.required) errors[question.id] = 'This question is required.'
      return
    }

    switch (question.questionType) {
      case 'SHORT_TEXT':
      case 'LONG_TEXT': {
        const text = String(value).trim()
        if (question.minLength && text.length < question.minLength) {
          errors[question.id] = `Use at least ${question.minLength} characters.`
        } else if (question.maxLength && text.length > question.maxLength) {
          errors[question.id] = `Use at most ${question.maxLength} characters.`
        }
        break
      }
      case 'EMAIL':
        if (!EMAIL_PATTERN.test(String(value).trim())) {
          errors[question.id] = 'Enter a valid email address.'
        }
        break
      case 'STAR_RATING':
      case 'NUMBER_RATING': {
        const numeric = Number(value)
        const min = question.minValue ?? (question.questionType === 'STAR_RATING' ? 1 : 0)
        const max = question.maxValue ?? (question.questionType === 'STAR_RATING' ? 5 : 10)
        if (Number.isNaN(numeric) || numeric < min || numeric > max) {
          errors[question.id] = `Enter a value between ${min} and ${max}.`
        } else if (question.questionType === 'STAR_RATING' && !Number.isInteger(numeric)) {
          errors[question.id] = 'Choose a whole star value.'
        }
        break
      }
      case 'CHECKBOX': {
        const count = Array.isArray(value) ? value.length : 0
        if (question.minSelections && count < question.minSelections) {
          errors[question.id] = `Select at least ${question.minSelections} option${question.minSelections === 1 ? '' : 's'}.`
        } else if (question.maxSelections && count > question.maxSelections) {
          errors[question.id] = `Select at most ${question.maxSelections} option${question.maxSelections === 1 ? '' : 's'}.`
        }
        break
      }
      default:
        break
    }

    if (!errors[question.id] && label && value === undefined) {
      errors[question.id] = 'Check this answer.'
    }
  })

  if (!form.allowAnonymous) {
    if (!respondentName.trim()) errors.respondentName = 'Your name is required.'
    if (!respondentEmail.trim()) {
      errors.respondentEmail = 'Your email is required.'
    } else if (!EMAIL_PATTERN.test(respondentEmail.trim())) {
      errors.respondentEmail = 'Enter a valid email address.'
    }
  }

  return errors
}

function buildAnswers(form, values) {
  const answers = []
  ;(form.questions || []).forEach((question) => {
    const value = values[question.id]
    if (isBlank(value)) return

    switch (question.questionType) {
      case 'SHORT_TEXT':
      case 'LONG_TEXT':
      case 'EMAIL':
      case 'DATE':
      case 'YES_NO':
        answers.push({ questionId: question.id, answerText: String(value).trim() })
        break
      case 'STAR_RATING':
      case 'NUMBER_RATING':
        answers.push({ questionId: question.id, numericValue: Number(value) })
        break
      case 'MULTIPLE_CHOICE':
      case 'DROPDOWN':
        answers.push({ questionId: question.id, selectedOptionIds: [value] })
        break
      case 'CHECKBOX':
        answers.push({ questionId: question.id, selectedOptionIds: value })
        break
      default:
        break
    }
  })
  return answers
}

export default function PublicFeedbackPage() {
  const { token } = useParams()
  const [status, setStatus] = useState('loading')
  const [form, setForm] = useState(null)
  const [loadError, setLoadError] = useState('')
  const [values, setValues] = useState({})
  const [errors, setErrors] = useState({})
  const [respondentName, setRespondentName] = useState('')
  const [respondentEmail, setRespondentEmail] = useState('')
  const [website, setWebsite] = useState('')
  const [submitError, setSubmitError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [submitted, setSubmitted] = useState(null)

  useEffect(() => {
    let active = true

    async function loadForm() {
      setStatus('loading')
      setLoadError('')
      try {
        const data = await publicApi.getForm(token)
        if (!active) return
        const questions = [...(data.questions || [])].sort((a, b) => a.displayOrder - b.displayOrder)
        setForm({ ...data, questions })
        setStatus('ready')
      } catch (error) {
        if (!active) return
        setLoadError(
          error.status === 404
            ? 'This feedback form is not available. The link may be invalid, unpublished, or the college is inactive.'
            : error.status === 0 || error.status >= 500
              ? 'We could not load this feedback form right now. Please try again in a moment.'
              : errorMessage(error),
        )
        setStatus('error')
      }
    }

    loadForm()
    return () => {
      active = false
    }
  }, [token])

  function setAnswer(questionId, value) {
    setValues((current) => ({ ...current, [questionId]: value }))
    setErrors((current) => {
      if (!current[questionId]) return current
      const next = { ...current }
      delete next[questionId]
      return next
    })
  }

  async function handleSubmit(event) {
    event.preventDefault()
    setSubmitError('')

    const validationErrors = validateSubmission(form, values, respondentName, respondentEmail)
    if (Object.keys(validationErrors).length > 0) {
      setErrors(validationErrors)
      setSubmitError('Please fix the highlighted answers and submit again.')
      window.setTimeout(() => {
        document.querySelector('.has-error')?.scrollIntoView({ behavior: 'smooth', block: 'center' })
      }, 0)
      return
    }

    const answers = buildAnswers(form, values)
    if (answers.length === 0) {
      setSubmitError('Please answer at least one question before you submit.')
      return
    }

    const payload = {
      answers,
      respondentName: respondentName.trim() || undefined,
      respondentEmail: respondentEmail.trim() || undefined,
      website: website || undefined,
    }

    setSubmitting(true)
    try {
      const result = await publicApi.submit(token, payload)
      setSubmitted({
        message: result?.message || form.successMessage || 'Thank you for your feedback!',
        responseId: result?.responseId,
      })
      window.scrollTo({ top: 0, behavior: 'smooth' })
    } catch (error) {
      if (error.status === 404) {
        setStatus('error')
        setLoadError('This feedback form is no longer available.')
      } else {
        setSubmitError(errorMessage(error))
      }
    } finally {
      setSubmitting(false)
    }
  }

  function resetForAnotherResponse() {
    setValues({})
    setErrors({})
    setRespondentName('')
    setRespondentEmail('')
    setWebsite('')
    setSubmitError('')
    setSubmitted(null)
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }

  return (
    <div className="public-page">
      <div className="public-wrap">
        <div className="public-card">
          {status === 'loading' && <Loading label="Loading feedback form…" />}

          {status === 'error' && (
            <div className="thank-you">
              <div className="thank-icon" style={{ background: 'var(--danger-soft)', borderColor: '#fecaca', color: 'var(--danger)' }}>
                !
              </div>
              <h2>Feedback form unavailable</h2>
              <p>{loadError}</p>
            </div>
          )}

          {status === 'ready' && submitted && (
            <div className="thank-you">
              <div className="thank-icon" aria-hidden="true">
                ✓
              </div>
              <h2>Thank you!</h2>
              <p>{submitted.message}</p>
              <button type="button" className="btn btn-secondary" onClick={resetForAnotherResponse}>
                Submit another response
              </button>
            </div>
          )}

          {status === 'ready' && !submitted && form && (
            <>
              <span className="public-college">{form.collegeName}</span>
              <h1>{form.title}</h1>
              {form.description ? <p className="public-desc">{form.description}</p> : null}

              <Alert type="error">{submitError}</Alert>

              <form onSubmit={handleSubmit} noValidate>
                <div className="hp-field" aria-hidden="true">
                  <label>
                    Website
                    <input
                      type="text"
                      name="website"
                      tabIndex={-1}
                      autoComplete="off"
                      value={website}
                      onChange={(event) => setWebsite(event.target.value)}
                    />
                  </label>
                </div>

                {!form.allowAnonymous && (
                  <div className="identity-box">
                    <p className="identity-title">Your details</p>
                    <label className="field">
                      <span className="label-text">Full name</span>
                      <input
                        className="control"
                        type="text"
                        autoComplete="name"
                        value={respondentName}
                        maxLength={150}
                        onChange={(event) => {
                          setRespondentName(event.target.value)
                          setErrors((current) => ({ ...current, respondentName: undefined }))
                        }}
                      />
                      {errors.respondentName ? <span className="q-error">{errors.respondentName}</span> : null}
                    </label>
                    <label className="field">
                      <span className="label-text">Email address</span>
                      <input
                        className="control"
                        type="email"
                        autoComplete="email"
                        value={respondentEmail}
                        maxLength={150}
                        onChange={(event) => {
                          setRespondentEmail(event.target.value)
                          setErrors((current) => ({ ...current, respondentEmail: undefined }))
                        }}
                      />
                      {errors.respondentEmail ? <span className="q-error">{errors.respondentEmail}</span> : null}
                    </label>
                  </div>
                )}

                {form.questions.length === 0 ? (
                  <div className="empty">This feedback form does not have any questions yet.</div>
                ) : (
                  form.questions.map((question) => (
                    <QuestionField
                      key={question.id}
                      question={question}
                      value={values[question.id]}
                      error={errors[question.id]}
                      disabled={submitting}
                      onChange={(value) => setAnswer(question.id, value)}
                    />
                  ))
                )}

                <button
                  type="submit"
                  className="btn btn-primary public-submit"
                  disabled={submitting || form.questions.length === 0}
                >
                  {submitting ? 'Submitting…' : 'Submit feedback'}
                </button>
              </form>
            </>
          )}
        </div>

        <p className="public-foot">
          {form?.allowAnonymous ? 'Your response is anonymous. ' : ''}
          Powered by Multi-College Feedback System
        </p>
      </div>
    </div>
  )
}
