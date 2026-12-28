import { Navigate, useLocation } from 'react-router-dom'
import { homePathForUser, useAuth } from '../auth/useAuth'

export default function ProtectedRoute({ role, children }) {
  const { user, initializing } = useAuth()
  const location = useLocation()

  if (initializing) {
    return (
      <div className="full-page-loading" role="status">
        <span className="spinner" aria-hidden="true" />
        <span>Checking your session…</span>
      </div>
    )
  }

  if (!user) {
    return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />
  }

  if (role && user.role !== role) {
    return <Navigate to={homePathForUser(user)} replace />
  }

  return children
}
