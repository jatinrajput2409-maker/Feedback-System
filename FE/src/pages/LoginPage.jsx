import { useState } from 'react'
import { Navigate, useLocation, useNavigate } from 'react-router-dom'
import Alert from '../components/Alert'
import { homePathForUser, useAuth } from '../auth/useAuth'
import { errorMessage } from '../lib/format'

export default function LoginPage() {
  const { user, initializing, login } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  const notice = location.state?.message
  const from = location.state?.from

  if (!initializing && user) {
    const home = homePathForUser(user)
    const target = from && from.startsWith(home) ? from : home
    return <Navigate to={target} replace />
  }

  async function handleSubmit(event) {
    event.preventDefault()
    setError('')
    if (!email.trim() || !password) {
      setError('Enter your email and password.')
      return
    }
    setBusy(true)
    try {
      const loggedIn = await login(email.trim(), password)
      const home = homePathForUser(loggedIn)
      const target = from && from.startsWith(home) ? from : home
      navigate(target, { replace: true })
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="login-page">
      <div className="login-card">
        <div className="login-brand">
          <span className="brand-mark">FB</span>
          <span>FeedbackHub</span>
        </div>
        <h1>Sign in</h1>
        <p className="login-sub">Use your administrator account to manage colleges and feedback.</p>

        <Alert type="success">{notice}</Alert>
        <Alert type="error">{error}</Alert>

        <form onSubmit={handleSubmit} noValidate>
          <label className="field">
            <span className="label-text">Email address</span>
            <input
              className="control"
              type="email"
              autoComplete="username"
              placeholder="you@example.com"
              value={email}
              onChange={(event) => setEmail(event.target.value)}
              required
            />
          </label>
          <label className="field">
            <span className="label-text">Password</span>
            <input
              className="control"
              type="password"
              autoComplete="current-password"
              placeholder="Enter your password"
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              required
            />
          </label>
          <button type="submit" className="btn btn-primary btn-block" disabled={busy}>
            {busy ? 'Signing in…' : 'Sign in'}
          </button>
        </form>

        <p className="login-hint">
          Public users do not need an account. Open the feedback link or QR code to submit feedback.
        </p>
      </div>
    </div>
  )
}
