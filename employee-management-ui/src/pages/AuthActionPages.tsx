import { useEffect, useState, type FormEvent, type ReactNode } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { requestEmailVerification, requestPasswordReset, resetPassword, verifyEmail } from '../services/auth'
import { getErrorMessage } from '../utils/errors'

function AuthCard({ title, children }: { title: string; children: ReactNode }) {
  return <main className="login-screen"><section className="login-card">
    <div className="login-brand"><span className="brand-mark">P</span><span>People<span className="brand-light">desk</span></span></div>
    <p className="eyebrow">ACCOUNT SECURITY</p><h1>{title}</h1>{children}
    <p className="login-subtitle"><Link to="/login">Return to sign in</Link></p>
  </section></main>
}

export function ForgotPasswordPage() {
  const [email, setEmail] = useState('')
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  async function submit(event: FormEvent) {
    event.preventDefault(); setBusy(true); setError(''); setMessage('')
    try { setMessage(await requestPasswordReset(email.trim())) } catch (reason) { setError(getErrorMessage(reason, 'Unable to request a password reset.')) } finally { setBusy(false) }
  }
  return <AuthCard title="Forgot password"><p className="login-subtitle">Enter your account email. If it is registered, we’ll send a reset link.</p>
    <form className="login-form" onSubmit={event => void submit(event)}><label>Email<input required type="email" autoComplete="email" value={email} onChange={event => setEmail(event.target.value)} /></label>
      {message && <p role="status" className="success-message">{message}</p>}{error && <p role="alert" className="login-error">{error}</p>}
      <button className="button button-primary" disabled={busy}>{busy ? 'Sending…' : 'Send reset link'}</button>
    </form>
  </AuthCard>
}

export function ResetPasswordPage() {
  const [params] = useSearchParams(); const token = params.get('token') ?? ''
  const [password, setPassword] = useState(''); const [confirm, setConfirm] = useState('')
  const [message, setMessage] = useState(''); const [error, setError] = useState(''); const [busy, setBusy] = useState(false)
  async function submit(event: FormEvent) {
    event.preventDefault(); setError(''); setMessage('')
    if (password !== confirm) { setError('Passwords do not match.'); return }
    setBusy(true)
    try { setMessage(await resetPassword(token, password)) } catch (reason) { setError(getErrorMessage(reason, 'This reset link is invalid or expired.')) } finally { setBusy(false) }
  }
  return <AuthCard title="Reset password"><p className="login-subtitle">Choose a strong password with at least 12 characters, upper and lower case, a number, and a symbol.</p>
    {!token ? <p role="alert" className="login-error">The reset link does not contain a token.</p> : <form className="login-form" onSubmit={event => void submit(event)}>
      <label>New password<input required minLength={12} maxLength={72} type="password" autoComplete="new-password" value={password} onChange={event => setPassword(event.target.value)} /></label>
      <label>Confirm password<input required minLength={12} maxLength={72} type="password" autoComplete="new-password" value={confirm} onChange={event => setConfirm(event.target.value)} /></label>
      {message && <p role="status" className="success-message">{message}</p>}{error && <p role="alert" className="login-error">{error}</p>}
      <button className="button button-primary" disabled={busy}>{busy ? 'Saving…' : 'Set new password'}</button>
    </form>}
  </AuthCard>
}

export function VerifyEmailPage() {
  const [params] = useSearchParams(); const token = params.get('token') ?? ''
  const [email, setEmail] = useState(''); const [message, setMessage] = useState(''); const [error, setError] = useState(''); const [busy, setBusy] = useState(false)
  useEffect(() => { if (!token) return; let active = true; void verifyEmail(token).then(value => { if (active) setMessage(value) }).catch(reason => { if (active) setError(getErrorMessage(reason, 'This verification link is invalid or expired.')) }); return () => { active = false } }, [token])
  async function resend(event: FormEvent) { event.preventDefault(); setBusy(true); setError(''); setMessage(''); try { setMessage(await requestEmailVerification(email.trim())) } catch (reason) { setError(getErrorMessage(reason, 'Unable to request a verification link.')) } finally { setBusy(false) } }
  return <AuthCard title="Email verification">{token ? <p role={error ? 'alert' : 'status'} className={error ? 'login-error' : 'success-message'}>{error || message || 'Verifying your email…'}</p> : <>
    <p className="login-subtitle">Request a new verification link. The response is the same whether or not the account exists.</p>
    <form className="login-form" onSubmit={event => void resend(event)}><label>Email<input required type="email" autoComplete="email" value={email} onChange={event => setEmail(event.target.value)} /></label>
      {message && <p role="status" className="success-message">{message}</p>}{error && <p role="alert" className="login-error">{error}</p>}
      <button className="button button-primary" disabled={busy}>{busy ? 'Sending…' : 'Send verification link'}</button>
    </form></>}</AuthCard>
}
