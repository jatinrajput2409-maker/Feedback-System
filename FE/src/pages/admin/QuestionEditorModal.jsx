import { useState } from 'react'
import Alert from '../../components/Alert'
import Modal from '../../components/Modal'
import { adminApi } from '../../lib/api'
import { OPTION_TYPES, QUESTION_TYPES } from '../../lib/constants'
import { errorMessage } from '../../lib/format'

function initialState(question) {
  return {
    questionText: question?.questionText || '',
    helpText: question?.helpText || '',
    questionType: question?.questionType || 'SHORT_TEXT',
    required: question ? Boolean(question.required) : true,
    displayOrder: question?.displayOrder ?? '',
    options: question?.options?.length ? question.options.map((option) => option.optionText) : ['', ''],
    minLength: question?.minLength ?? '',
    maxLength: question?.maxLength ?? '',
    validationPattern: question?.validationPattern || '',
    minValue: question?.minValue ?? '',
    maxValue: question?.maxValue ?? '',
    minSelections: question?.minSelections ?? '',
    maxSelections: question?.maxSelections ?? '',
  }
}

function toNumber(value, label) {
  if (value === '' || value === null || value === undefined) return undefined
  const number = Number(value)
  if (Number.isNaN(number)) throw new Error(`${label} must be a number.`)
  return number
}

export default function QuestionEditorModal({ formId, question, onClose, onSaved }) {
  const [fields, setFields] = useState(() => initialState(question))
  const [formError, setFormError] = useState('')
  const [saving, setSaving] = useState(false)

  const type = fields.questionType
  const isOptionType = OPTION_TYPES.includes(type)
  const isTextType = type === 'SHORT_TEXT' || type === 'LONG_TEXT'
  const isRatingType = type === 'STAR_RATING' || type === 'NUMBER_RATING'

  function setField(field, value) {
    setFields((current) => ({ ...current, [field]: value }))
  }

  function handleTypeChange(event) {
    const nextType = event.target.value
    setFields((current) => ({
      ...current,
      questionType: nextType,
      options: OPTION_TYPES.includes(nextType)
        ? current.options.length >= 2
          ? current.options
          : ['', '']
        : ['', ''],
      minLength: '',
      maxLength: '',
      validationPattern: '',
      minValue: '',
      maxValue: '',
      minSelections: '',
      maxSelections: '',
    }))
  }

  function updateOption(index, value) {
    setFields((current) => ({
      ...current,
      options: current.options.map((option, optionIndex) => (optionIndex === index ? value : option)),
    }))
  }

  function addOption() {
    setFields((current) => ({ ...current, options: [...current.options, ''] }))
  }

  function removeOption(index) {
    setFields((current) => ({
      ...current,
      options: current.options.filter((_, optionIndex) => optionIndex !== index),
    }))
  }

  async function handleSubmit(event) {
    event.preventDefault()
    setFormError('')

    if (!fields.questionText.trim()) {
      setFormError('Question text is required.')
      return
    }

    let payload
    try {
      payload = {
        questionText: fields.questionText.trim(),
        helpText: fields.helpText.trim() || null,
        questionType: type,
        required: fields.required,
      }

      const order = toNumber(fields.displayOrder, 'Display order')
      if (order !== undefined) {
        if (!Number.isInteger(order) || order < 0) {
          throw new Error('Display order must be zero or a positive whole number.')
        }
        payload.displayOrder = order
      }

      if (isOptionType) {
        const cleaned = fields.options.map((option) => option.trim()).filter(Boolean)
        if (cleaned.length < 2) {
          throw new Error('Add at least two options.')
        }
        payload.options = cleaned.map((optionText) => ({ optionText }))
        if (type === 'CHECKBOX') {
          const minSelections = toNumber(fields.minSelections, 'Minimum selections')
          const maxSelections = toNumber(fields.maxSelections, 'Maximum selections')
          if (minSelections !== undefined) payload.minSelections = minSelections
          if (maxSelections !== undefined) payload.maxSelections = maxSelections
        }
      } else if (isTextType) {
        const minLength = toNumber(fields.minLength, 'Minimum length')
        const maxLength = toNumber(fields.maxLength, 'Maximum length')
        if (minLength !== undefined) payload.minLength = minLength
        if (maxLength !== undefined) payload.maxLength = maxLength
        if (fields.validationPattern.trim()) payload.validationPattern = fields.validationPattern.trim()
      } else if (isRatingType) {
        const minValue = toNumber(fields.minValue, 'Minimum value')
        const maxValue = toNumber(fields.maxValue, 'Maximum value')
        if (minValue !== undefined) payload.minValue = minValue
        if (maxValue !== undefined) payload.maxValue = maxValue
      }
    } catch (err) {
      setFormError(err.message)
      return
    }

    setSaving(true)
    try {
      if (question) {
        await adminApi.updateQuestion(question.id, payload)
        onSaved('Question updated successfully.')
      } else {
        await adminApi.addQuestion(formId, payload)
        onSaved('Question added successfully.')
      }
    } catch (err) {
      setFormError(errorMessage(err))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Modal
      title={question ? 'Edit question' : 'Add question'}
      onClose={onClose}
      size="lg"
      footer={
        <>
          <button type="button" className="btn btn-secondary" onClick={onClose}>
            Cancel
          </button>
          <button type="submit" form="question-editor-form" className="btn btn-primary" disabled={saving}>
            {saving ? 'Saving…' : question ? 'Save question' : 'Add question'}
          </button>
        </>
      }
    >
      <Alert type="error">{formError}</Alert>
      <form id="question-editor-form" onSubmit={handleSubmit} noValidate>
        <label className="field">
          <span className="label-text">Question text *</span>
          <textarea
            className="control"
            rows="2"
            value={fields.questionText}
            maxLength={2000}
            placeholder="e.g. How would you rate your overall experience?"
            onChange={(event) => setField('questionText', event.target.value)}
            required
          />
        </label>

        <div className="field-row">
          <label className="field">
            <span className="label-text">Question type *</span>
            <select className="control" value={type} onChange={handleTypeChange}>
              {QUESTION_TYPES.map((option) => (
                <option key={option.value} value={option.value}>
                  {option.label}
                </option>
              ))}
            </select>
          </label>
          <label className="field">
            <span className="label-text">Display order</span>
            <input
              className="control"
              type="number"
              min="0"
              step="1"
              value={fields.displayOrder}
              placeholder={question ? '' : 'Auto (added at the end)'}
              onChange={(event) => setField('displayOrder', event.target.value)}
            />
          </label>
        </div>

        <label className="field">
          <span className="label-text">Help text</span>
          <input
            className="control"
            value={fields.helpText}
            maxLength={500}
            placeholder="Optional hint shown under the question"
            onChange={(event) => setField('helpText', event.target.value)}
          />
        </label>

        <label className="check">
          <input
            type="checkbox"
            checked={fields.required}
            onChange={(event) => setField('required', event.target.checked)}
          />
          This question is required
        </label>

        <div className="question-editor">
          {isOptionType && (
            <>
              <div className="field">
                <span className="label-text">Options *</span>
                {fields.options.map((option, index) => (
                  <div className="option-editor-row" key={index}>
                    <input
                      className="control"
                      value={option}
                      maxLength={255}
                      placeholder={`Option ${index + 1}`}
                      onChange={(event) => updateOption(index, event.target.value)}
                    />
                    <button
                      type="button"
                      className="icon-btn"
                      disabled={fields.options.length <= 2}
                      onClick={() => removeOption(index)}
                      aria-label={`Remove option ${index + 1}`}
                    >
                      ✕
                    </button>
                  </div>
                ))}
                <div>
                  <button type="button" className="btn btn-secondary btn-sm" onClick={addOption}>
                    + Add option
                  </button>
                </div>
                {type === 'CHECKBOX' && (
                  <span className="hint" style={{ marginTop: 4 }}>
                    Respondents can select more than one option.
                  </span>
                )}
              </div>

              {type === 'CHECKBOX' && (
                <div className="field-row">
                  <label className="field">
                    <span className="label-text">Minimum selections</span>
                    <input
                      className="control"
                      type="number"
                      min="0"
                      step="1"
                      value={fields.minSelections}
                      placeholder="1 if required, else 0"
                      onChange={(event) => setField('minSelections', event.target.value)}
                    />
                  </label>
                  <label className="field">
                    <span className="label-text">Maximum selections</span>
                    <input
                      className="control"
                      type="number"
                      min="1"
                      step="1"
                      value={fields.maxSelections}
                      placeholder="Number of options"
                      onChange={(event) => setField('maxSelections', event.target.value)}
                    />
                  </label>
                </div>
              )}
            </>
          )}

          {isTextType && (
            <>
              <div className="field-row">
                <label className="field">
                  <span className="label-text">Minimum length</span>
                  <input
                    className="control"
                    type="number"
                    min="0"
                    step="1"
                    value={fields.minLength}
                    placeholder="0 (default)"
                    onChange={(event) => setField('minLength', event.target.value)}
                  />
                </label>
                <label className="field">
                  <span className="label-text">Maximum length</span>
                  <input
                    className="control"
                    type="number"
                    min="1"
                    step="1"
                    value={fields.maxLength}
                    placeholder={type === 'SHORT_TEXT' ? '255 (default)' : '5000 (default)'}
                    onChange={(event) => setField('maxLength', event.target.value)}
                  />
                </label>
              </div>
              <label className="field">
                <span className="label-text">Validation pattern (regular expression)</span>
                <input
                  className="control"
                  value={fields.validationPattern}
                  maxLength={500}
                  placeholder="Optional, e.g. ^[A-Za-z ]+$"
                  onChange={(event) => setField('validationPattern', event.target.value)}
                />
                <span className="hint">The whole answer must match this pattern.</span>
              </label>
            </>
          )}

          {isRatingType && (
            <div className="field-row">
              <label className="field">
                <span className="label-text">Minimum value</span>
                <input
                  className="control"
                  type="number"
                  step="1"
                  value={fields.minValue}
                  placeholder={type === 'STAR_RATING' ? '1 (default)' : '0 (default)'}
                  onChange={(event) => setField('minValue', event.target.value)}
                />
              </label>
              <label className="field">
                <span className="label-text">Maximum value</span>
                <input
                  className="control"
                  type="number"
                  step="1"
                  value={fields.maxValue}
                  placeholder={type === 'STAR_RATING' ? '5 (default)' : '10 (default)'}
                  onChange={(event) => setField('maxValue', event.target.value)}
                />
              </label>
            </div>
          )}

          {!isOptionType && !isTextType && !isRatingType && (
            <p className="muted small" style={{ margin: 0 }}>
              This question type does not need extra settings. Respondents will answer it with the matching
              input on the public form.
            </p>
          )}
        </div>
      </form>
    </Modal>
  )
}
