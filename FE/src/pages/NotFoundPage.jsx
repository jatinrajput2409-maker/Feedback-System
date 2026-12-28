import { Link } from 'react-router-dom'
import { useAuth, homePathForUser } from '../auth/useAuth'

export default function NotFoundPage() {
  const { user } = useAuth()
  const target = user ? homePathForUser(user) : '/login'

  return (
    <div className="login-page">
      <div className="login-card" style={{ textAlign: 'center' }}>
        <div className="brand-mark" style={{ margin: '0 auto 16px' }}>
          ?
        </div>
        <h1>Page not found</h1>
        <p className="login-sub">The page you are looking for does not exist or has moved.</p>
        <Link className="btn btn-primary btn-block" to={target}>
          Go to home
        </Link>
      </div>
    </div>
  )
}
