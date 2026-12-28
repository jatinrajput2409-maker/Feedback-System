export default function QuestionField({ question, value, onChange, error, disabled }) {
  const type = question.questionType
  const options = question.options || []

  function renderBody() {
    switch (type) {
      case 'SHORT_TEXT':
        return (
          <input
            className="control"
            type="text"
            value={value || ''}
            maxLength={question.maxLength || undefined}
            disabled={disabled}
            placeholder="Your answer"
            onChange={(event) => onChange(event.target.value)}
          />
        )

      case 'LONG_TEXT':
        return (
          <textarea
            className="control"
            rows="4"
            value={value || ''}
            maxLength={question.maxLength || undefined}
            disabled={disabled}
            placeholder="Your answer"
            onChange={(event) => onChange(event.target.value)}
          />
        )

      case 'EMAIL':
        return (
          <input
            className="control"
            type="email"
            value={value || ''}
            disabled={disabled}
            placeholder="name@example.com"
            onChange={(event) => onChange(event.target.value)}
          />
        )

      case 'DATE':
        return (
          <input
            className="control"
            type="date"
            value={value || ''}
            disabled={disabled}
            onChange={(event) => onChange(event.target.value)}
          />
        )

      case 'YES_NO':
        return (
          <div className="options" role="radiogroup" aria-label={question.questionText}>
            {['Yes', 'No'].map((label) => (
              <label key={label} className={`option ${value === label ? 'selected' : ''}`}>
                <input
                  type="radio"
                  name={`question-${question.id}`}
                  checked={value === label}
                  disabled={disabled}
                  onChange={() => onChange(label)}
                />
                {label}
              </label>
            ))}
          </div>
        )

      case 'MULTIPLE_CHOICE':
      case 'DROPDOWN':
        return (
          <select
            className="control"
            value={value || ''}
            disabled={disabled}
            onChange={(event) => onChange(event.target.value)}
          >
            <option value="">Select an option</option>
            {options.map((option) => (
              <option key={option.id} value={option.id}>
                {option.optionText}
              </option>
            ))}
          </select>
        )

      case 'CHECKBOX': {
        const selected = Array.isArray(value) ? value : []
        const toggle = (optionId) => {
          onChange(
            selected.includes(optionId)
              ? selected.filter((id) => id !== optionId)
              : [...selected, optionId],
          )
        }
        return (
          <div className="options">
            {options.map((option) => (
              <label
                key={option.id}
                className={`option ${selected.includes(option.id) ? 'selected' : ''}`}
              >
                <input
                  type="checkbox"
                  checked={selected.includes(option.id)}
                  disabled={disabled}
                  onChange={() => toggle(option.id)}
                />
                {option.optionText}
              </label>
            ))}
          </div>
        )
      }

      case 'STAR_RATING': {
        const min = question.minValue ?? 1
        const max = question.maxValue ?? 5
        const stars = []
        for (let star = min; star <= max; star += 1) stars.push(star)
        return (
          <div className="star-picker" role="group" aria-label={question.questionText}>
            {stars.map((star) => (
              <button
                key={star}
                type="button"
                className={`star-btn ${value !== undefined && value !== null && value !== '' && star <= value ? 'on' : ''}`}
                disabled={disabled}
                aria-label={`${star} star${star === 1 ? '' : 's'}`}
                aria-pressed={value === star}
                onClick={() => onChange(star)}
              >
                ★
              </button>
            ))}
            {value !== undefined && value !== null && value !== '' ? (
              <span className="rating-value">
                {value} / {max}
              </span>
            ) : null}
          </div>
        )
      }

      case 'NUMBER_RATING': {
        const min = question.minValue ?? 0
        const max = question.maxValue ?? 10
        return (
          <div className="rating-scale">
            <input
              className="control"
              type="number"
              min={min}
              max={max}
              step="any"
              value={value ?? ''}
              disabled={disabled}
              placeholder={`${min} – ${max}`}
              onChange={(event) => onChange(event.target.value)}
            />
            <span className="muted small">
              Scale: {min} to {max}
            </span>
          </div>
        )
      }

      default:
        return (
          <input
            className="control"
            type="text"
            value={value || ''}
            disabled={disabled}
            onChange={(event) => onChange(event.target.value)}
          />
        )
    }
  }

  return (
    <div className={`q-block ${error ? 'has-error' : ''}`}>
      <p className="q-text">
        {question.questionText}
        {question.required ? (
          <span className="req" aria-hidden="true">
            *
          </span>
        ) : null}
      </p>
      {question.helpText ? <p className="q-help">{question.helpText}</p> : null}
      <div className="q-body">{renderBody()}</div>
      {error ? <div className="q-error">{error}</div> : null}
    </div>
  )
}
