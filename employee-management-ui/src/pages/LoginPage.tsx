import { useState, type FormEvent } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../contexts/AuthContext'
import { getErrorMessage } from '../utils/errors'

export function LoginPage() {
  const { login, loading } = useAuth()
  const location = useLocation()
  const navigate = useNavigate()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const successMessage = (location.state as { message?: string } | null)?.message

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    setError('')
    try {
      await login(email.trim(), password)
      const destination = (location.state as { from?: string } | null)?.from
      // The server remains the authority for permissions; role routing only selects a useful landing page.
      navigate(destination && destination !== '/login' ? destination : '/', { replace: true })
    } catch (reason) {
      setError(getErrorMessage(reason, 'Unable to sign in. Check your email and password.'))
    }
  }

  return <main className="login-screen"><section className="login-card">
    <div className="login-brand"><span className="brand-mark">P</span><span>People<span className="brand-light">desk</span></span></div>
    <p className="eyebrow">EMPLOYEE MANAGEMENT</p><h1>Welcome back</h1><p className="login-subtitle">Sign in to continue to your workspace.</p>
    <form className="login-form" onSubmit={event => void submit(event)}>
      <label>Email<input autoComplete="username" type="email" required value={email} onChange={event => setEmail(event.target.value)} /></label>
      <label>Password<input autoComplete="current-password" type="password" required value={password} onChange={event => setPassword(event.target.value)} /></label>
      {error && <p role="alert" className="login-error">{error}</p>}
      {successMessage && <p role="status" className="success-message">{successMessage}</p>}
      <button className="button button-primary" disabled={loading}>{loading ? 'Signing in…' : 'Sign in'}</button>
    </form>
    <div className="login-links"><a href="/forgot-password">Forgot password?</a><a href="/verify-email">Resend verification email</a></div>
  </section></main>
}
