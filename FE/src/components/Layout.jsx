import { useState } from 'react'
import { NavLink, Outlet, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/useAuth'
import { errorMessage, initials } from '../lib/format'
import Alert from './Alert'
import Modal from './Modal'

const NAV = {
  superadmin: {
    area: 'Super Admin',
    title: 'Platform administration',
    links: [
      { to: '/superadmin', label: 'Dashboard', icon: '▦', end: true },
      { to: '/superadmin/colleges', label: 'Colleges', icon: '🏛' },
      { to: '/superadmin/admins', label: 'Administrators', icon: '👥' },
      { to: '/superadmin/logs', label: 'Activity Logs', icon: '🕘' },
    ],
  },
  admin: {
    area: 'College Admin',
    title: 'Feedback management',
    links: [
      { to: '/admin', label: 'Dashboard', icon: '▦', end: true },
      { to: '/admin/forms', label: 'Feedback Forms', icon: '📝' },
      { to: '/admin/responses', label: 'Responses', icon: '📥' },
      { to: '/admin/analytics', label: 'Analytics', icon: '📊' },
      { to: '/admin/reports', label: 'PDF Reports', icon: '📄' },
    ],
  },
}

export default function Layout({ area }) {
  const { user, logout, changePassword } = useAuth()
  const navigate = useNavigate()
  const [menuOpen, setMenuOpen] = useState(false)
  const [passwordOpen, setPasswordOpen] = useState(false)
  const [passwordForm, setPasswordForm] = useState({
    currentPassword: '',
    newPassword: '',
    confirmPassword: '',
  })
  const [passwordError, setPasswordError] = useState('')
  const [passwordBusy, setPasswordBusy] = useState(false)

  const config = NAV[area] || NAV.admin
  const roleLabel = user?.role === 'SUPER_ADMIN' ? 'Super Admin' : 'College Admin'
  const contextLabel = user?.role === 'SUPER_ADMIN' ? 'Platform' : user?.collegeName || 'College'

  async function handleLogout() {
    await logout()
    navigate('/login', { replace: true })
  }

  function openPasswordModal() {
    setPasswordForm({ currentPassword: '', newPassword: '', confirmPassword: '' })
    setPasswordError('')
    setPasswordOpen(true)
  }

  async function handlePasswordSubmit(event) {
    event.preventDefault()
    setPasswordError('')
    const { currentPassword, newPassword, confirmPassword } = passwordForm

    if (!currentPassword) {
      setPasswordError('Enter your current password.')
      return
    }
    if (newPassword.length < 8) {
      setPasswordError('New password must be at least 8 characters long.')
      return
    }
    if (newPassword !== confirmPassword) {
      setPasswordError('New password and confirmation do not match.')
      return
    }
    if (newPassword === currentPassword) {
      setPasswordError('New password must be different from the current password.')
      return
    }

    setPasswordBusy(true)
    try {
      await changePassword(currentPassword, newPassword)
      setPasswordOpen(false)
      navigate('/login', {
        replace: true,
        state: { message: 'Password changed successfully. Please log in again with your new password.' },
      })
    } catch (error) {
      setPasswordError(errorMessage(error))
    } finally {
      setPasswordBusy(false)
    }
  }

  return (
    <div className="app-shell">
      {menuOpen && <div className="sidebar-backdrop" onClick={() => setMenuOpen(false)} aria-hidden="true" />}
      <aside className={`sidebar ${menuOpen ? 'open' : ''}`}>
        <div className="sidebar-brand">
          <span className="brand-mark">FB</span>
          <span>
            FeedbackHub
            <small>{config.area}</small>
          </span>
        </div>
        <nav className="sidebar-nav" aria-label="Main navigation">
          <div className="sidebar-section-label">Menu</div>
          {config.links.map((link) => (
            <NavLink
              key={link.to}
              to={link.to}
              end={link.end}
              onClick={() => setMenuOpen(false)}
              className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}
            >
              <span className="nav-icon" aria-hidden="true">
                {link.icon}
              </span>
              {link.label}
            </NavLink>
          ))}
        </nav>
        <div className="sidebar-footer">
          {contextLabel}
          <br />
          Multi-College Feedback System
        </div>
      </aside>

      <div className="app-main">
        <header className="topbar">
          <div className="topbar-left">
            <button
              type="button"
              className="menu-btn"
              onClick={() => setMenuOpen((open) => !open)}
              aria-label="Toggle navigation menu"
            >
              ☰
            </button>
            <span className="topbar-title">{config.title}</span>
          </div>
          <div className="topbar-user">
            <div className="user-chip" title={user?.email}>
              <span className="avatar" aria-hidden="true">
                {initials(user?.fullName)}
              </span>
              <span className="user-meta">
                <strong>{user?.fullName}</strong>
                <span>{roleLabel}</span>
              </span>
            </div>
            <button type="button" className="btn btn-ghost btn-sm" onClick={openPasswordModal}>
              Password
            </button>
            <button type="button" className="btn btn-secondary btn-sm" onClick={handleLogout}>
              Logout
            </button>
          </div>
        </header>

        <main className="page-content">
          <Outlet />
        </main>
      </div>

      {passwordOpen && (
        <Modal
          title="Change password"
          onClose={() => setPasswordOpen(false)}
          footer={
            <>
              <button type="button" className="btn btn-secondary" onClick={() => setPasswordOpen(false)}>
                Cancel
              </button>
              <button type="submit" form="change-password-form" className="btn btn-primary" disabled={passwordBusy}>
                {passwordBusy ? 'Updating…' : 'Update password'}
              </button>
            </>
          }
        >
          <Alert type="error">{passwordError}</Alert>
          <form id="change-password-form" onSubmit={handlePasswordSubmit}>
            <label className="field">
              <span className="label-text">Current password</span>
              <input
                className="control"
                type="password"
                autoComplete="current-password"
                value={passwordForm.currentPassword}
                onChange={(event) =>
                  setPasswordForm((form) => ({ ...form, currentPassword: event.target.value }))
                }
                required
              />
            </label>
            <label className="field">
              <span className="label-text">New password</span>
              <input
                className="control"
                type="password"
                autoComplete="new-password"
                value={passwordForm.newPassword}
                onChange={(event) => setPasswordForm((form) => ({ ...form, newPassword: event.target.value }))}
                required
              />
              <span className="hint">Use at least 8 characters. You will be asked to log in again.</span>
            </label>
            <label className="field">
              <span className="label-text">Confirm new password</span>
              <input
                className="control"
                type="password"
                autoComplete="new-password"
                value={passwordForm.confirmPassword}
                onChange={(event) =>
                  setPasswordForm((form) => ({ ...form, confirmPassword: event.target.value }))
                }
                required
              />
            </label>
          </form>
        </Modal>
      )}
    </div>
  )
}
