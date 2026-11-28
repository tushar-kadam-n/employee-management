const EMAIL_PATTERN = /^[a-z0-9!#$%&'*+/=?^_`{|}~-]+(?:\.[a-z0-9!#$%&'*+/=?^_`{|}~-]+)*@[a-z0-9](?:[a-z0-9-]*[a-z0-9])?(?:\.[a-z0-9](?:[a-z0-9-]*[a-z0-9])?)+$/i

export function normalizeEmail(value: string): string {
  return value.trim()
}

export function emailValidationError(value: string, required = true, maxLength = 254): string {
  const email = normalizeEmail(value)
  if (!email) return required ? 'Email is required.' : ''
  if (email.length > maxLength || !EMAIL_PATTERN.test(email)) return 'Enter a valid email address.'
  return ''
}
