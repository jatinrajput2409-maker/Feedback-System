import { useState } from 'react'

export default function PasswordField({
  label,
  hint,
  id,
  value,
  onChange,
  autoComplete,
  placeholder,
  disabled,
  required = true,
}) {
  const [visible, setVisible] = useState(false)

  return (
    <div className="field">
      <label className="label-text" htmlFor={id}>
        {label}
      </label>
      <div className="password-wrap">
        <input
          id={id}
          className="control password-input"
          type={visible ? 'text' : 'password'}
          autoComplete={autoComplete}
          placeholder={placeholder}
          value={value}
          onChange={onChange}
          disabled={disabled}
          required={required}
        />
        <button
          type="button"
          className="password-toggle"
          onClick={() => setVisible((show) => !show)}
          aria-label={visible ? 'Hide password' : 'Show password'}
          aria-pressed={visible}
          title={visible ? 'Hide password' : 'Show password'}
          disabled={disabled}
        >
          {visible ? (
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
              <path d="M17.94 17.94A10.94 10.94 0 0 1 12 20c-6.5 0-10-8-10-8a18.4 18.4 0 0 1 4.06-5.06" />
              <path d="M9.9 4.24A10.6 10.6 0 0 1 12 4c6.5 0 10 8 10 8a18.5 18.5 0 0 1-2.16 3.19" />
              <path d="M14.12 14.12a3 3 0 1 1-4.24-4.24" />
              <path d="M2 2l20 20" />
            </svg>
          ) : (
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
              <path d="M2 12s3.5-8 10-8 10 8 10 8-3.5 8-10 8S2 12 2 12z" />
              <circle cx="12" cy="12" r="3" />
            </svg>
          )}
        </button>
      </div>
      {hint && <span className="hint">{hint}</span>}
    </div>
  )
}
