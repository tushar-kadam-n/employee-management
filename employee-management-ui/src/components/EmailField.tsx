import { useState } from 'react'
import { emailValidationError, normalizeEmail } from '../utils/email'

interface EmailFieldProps {
  label?: string
  value: string
  onChange: (value: string) => void
  required?: boolean
  disabled?: boolean
  maxLength?: number
  autoComplete?: string
  submitted?: boolean
}

export function EmailField({ label = 'Email', value, onChange, required = false, disabled = false, maxLength = 254, autoComplete = 'email', submitted = false }: EmailFieldProps) {
  const [touched, setTouched] = useState(false)
  const error = touched || submitted ? emailValidationError(value, required, maxLength) : ''

  return <label className="email-field">{label}{required && <> <span aria-hidden="true">*</span></>}
    <input
      type="email"
      autoComplete={autoComplete}
      required={required}
      maxLength={maxLength}
      disabled={disabled}
      value={value}
      aria-invalid={Boolean(error)}
      aria-describedby={error ? 'email-field-error' : undefined}
      onChange={event => onChange(event.target.value)}
      onBlur={event => { setTouched(true); onChange(normalizeEmail(event.target.value)) }}
    />
    {error && <small id="email-field-error" className="field-error" role="alert">{error}</small>}
  </label>
}
