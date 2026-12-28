import { useState } from 'react'
import Alert from '../../components/Alert'
import Modal from '../../components/Modal'
import { adminApi } from '../../lib/api'
import { OPTION_TYPES, QUESTION_TYPE_LABELS } from '../../lib/constants'
import { errorMessage } from '../../lib/format'
import FieldIcon from './FieldIcon'
import { FIELD_META, FIELD_TYPES } from './fieldTypes'

function initialState(question, initialType) {
  const type = question?.questionType || initialType || 'SHORT_TEXT'
  return {
    questionText: question?.questionText || '',
    helpText: question?.helpText || '',
    questionType: type,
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

export default function QuestionEditorModal({ formId, question, initialType, onClose, onSaved }) {
  const [fields, setFields] = useState(() => initialState(question, initialType))
  const [formError, setFormError] = useState('')
  const [success, setSuccess] = useState('')
  const [saving, setSaving] = useState('')

  const type = fields.questionType
  const isOptionType = OPTION_TYPES.includes(type)
  const isTextType = type === 'SHORT_TEXT' || type === 'LONG_TEXT'
  const isRatingType = type === 'STAR_RATING' || type === 'NUMBER_RATING'

  function setField(field, value) {
    setFields((current) => ({ ...current, [field]: value }))
  }

  function handleTypeChange(nextType) {
    if (nextType === type) return
    setFormError('')
    setSuccess('')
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

  function buildPayload() {
    const payload = {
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

    return payload
  }

  async function handleSubmit(event, saveAnother = false) {
    event.preventDefault()
    setFormError('')
    setSuccess('')

    if (!fields.questionText.trim()) {
      setFormError('Question text is required.')
      return
    }

    let payload
    try {
      payload = buildPayload()
    } catch (err) {
      setFormError(err.message)
      return
    }

    setSaving(saveAnother ? 'another' : 'save')
    try {
      if (question) {
        await adminApi.updateQuestion(question.id, payload)
        onSaved('Question updated successfully.', false)
      } else {
        await adminApi.addQuestion(formId, payload)
        if (saveAnother) {
          setFields(initialState(null, type))
          setSuccess('Field added. Add the next field now.')
          onSaved('Question added successfully.', true)
        } else {
          onSaved('Question added successfully.', false)
        }
      }
    } catch (err) {
      setFormError(errorMessage(err))
    } finally {
      setSaving('')
    }
  }

  const meta = FIELD_META[type] || { label: type, desc: '' }

  return (
    <Modal
      title={question ? 'Edit field' : 'Add a field'}
      onClose={onClose}
      size="lg"
      footer={
        <>
          <button type="button" className="btn btn-secondary" onClick={onClose}>
            Cancel
          </button>
          {!question && (
            <button
              type="button"
              className="btn btn-secondary"
              disabled={saving !== ''}
              onClick={(event) => handleSubmit(event, true)}
            >
              {saving === 'another' ? 'Saving…' : 'Save & add another'}
            </button>
          )}
          <button
            type="submit"
            form="question-editor-form"
            className="btn btn-primary"
            disabled={saving !== ''}
          >
            {saving === 'save' ? 'Saving…' : question ? 'Save changes' : 'Add field'}
          </button>
        </>
      }
    >
      <Alert type="success">{success}</Alert>
      <Alert type="error">{formError}</Alert>

      <form id="question-editor-form" onSubmit={handleSubmit} noValidate>
        {!question && (
          <div className="field">
            <span className="label-text">Choose a field type</span>
            <div className="field-type-grid" role="radiogroup" aria-label="Field type">
              {FIELD_TYPES.map((value) => (
                <button
                  key={value}
                  type="button"
                  role="radio"
                  aria-checked={type === value}
                  className={`type-tile ${type === value ? 'is-active' : ''}`}
                  onClick={() => handleTypeChange(value)}
                >
                  <span className="type-tile-icon">
                    <FieldIcon type={value} size={18} />
                  </span>
                  <span className="type-tile-text">
                    <strong>{QUESTION_TYPE_LABELS[value] || value}</strong>
                    <small>{FIELD_META[value]?.desc}</small>
                  </span>
                </button>
              ))}
            </div>
          </div>
        )}

        {question && (
          <div className="field-type-current">
            <span className="type-tile-icon">
              <FieldIcon type={type} size={18} />
            </span>
            <div>
              <strong>{meta.label}</strong>
              <small>Field type is fixed after creation. Delete and add a new field to change it.</small>
            </div>
          </div>
        )}

        <div className="fb-form-section">
          <p className="fb-form-section-title">Field details</p>

          <label className="field">
            <span className="label-text">Question / label *</span>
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

          <label className="field">
            <span className="label-text">Helper text</span>
            <input
              className="control"
              value={fields.helpText}
              maxLength={500}
              placeholder="Optional hint shown under the question"
              onChange={(event) => setField('helpText', event.target.value)}
            />
          </label>

          <div className="field-row">
            <label className="field">
              <span className="label-text">Field type</span>
              <select
                className="control"
                value={type}
                disabled={Boolean(question)}
                onChange={(event) => handleTypeChange(event.target.value)}
              >
                {FIELD_TYPES.map((value) => (
                  <option key={value} value={value}>
                    {QUESTION_TYPE_LABELS[value] || value}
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
                placeholder={question ? 'Unchanged' : 'Auto (added at the end)'}
                onChange={(event) => setField('displayOrder', event.target.value)}
              />
            </label>
          </div>

          <label className="switch-row">
            <span className="switch-text">
              <strong>Required field</strong>
              <small>
                {fields.required
                  ? 'Respondents must answer this field before submitting.'
                  : 'Respondents can skip this field.'}
              </small>
            </span>
            <span className="switch">
              <input
                type="checkbox"
                checked={fields.required}
                onChange={(event) => setField('required', event.target.checked)}
              />
              <span className="switch-track" aria-hidden="true" />
            </span>
          </label>
        </div>

        {(isOptionType || isTextType || isRatingType) && (
          <div className="fb-form-section">
            <p className="fb-form-section-title">Validation &amp; options</p>

            {isOptionType && (
              <>
                <div className="field">
                  <span className="label-text">Options *</span>
                  <div className="option-list">
                    {fields.options.map((option, index) => (
                      <div className="option-editor-row" key={index}>
                        <span className="option-index">{index + 1}</span>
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
                  </div>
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
          </div>
        )}
      </form>
    </Modal>
  )
}
