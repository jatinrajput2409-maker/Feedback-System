import { useCallback, useEffect, useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { AuthContext } from './context'
import { authApi, SESSION_EXPIRED_EVENT, tokenStore } from '../lib/api'

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [initializing, setInitializing] = useState(true)
  const navigate = useNavigate()

  useEffect(() => {
    let active = true

    async function restoreSession() {
      if (!tokenStore.getAccess() && !tokenStore.getRefresh()) {
        if (active) setInitializing(false)
        return
      }
      try {
        const profile = await authApi.me()
        if (active) setUser(profile)
      } catch {
        tokenStore.clear()
        if (active) setUser(null)
      } finally {
        if (active) setInitializing(false)
      }
    }

    restoreSession()
    return () => {
      active = false
    }
  }, [])

  useEffect(() => {
    const onSessionExpired = () => {
      setUser(null)
      navigate('/login', {
        replace: true,
        state: { message: 'Your session has expired. Please log in again.' },
      })
    }
    window.addEventListener(SESSION_EXPIRED_EVENT, onSessionExpired)
    return () => window.removeEventListener(SESSION_EXPIRED_EVENT, onSessionExpired)
  }, [navigate])

  const login = useCallback(async (email, password) => {
    const data = await authApi.login({ email, password })
    tokenStore.set(data.accessToken, data.refreshToken)
    setUser(data.user)
    return data.user
  }, [])

  const logout = useCallback(async () => {
    try {
      await authApi.logout()
    } catch {
      // The session may already be invalid on the server. Clear it locally anyway.
    }
    tokenStore.clear()
    setUser(null)
  }, [])

  const changePassword = useCallback(async (currentPassword, newPassword) => {
    await authApi.changePassword({ currentPassword, newPassword })
    // The backend revokes all refresh tokens after a password change, so ask for a fresh login.
    tokenStore.clear()
    setUser(null)
  }, [])

  const value = useMemo(
    () => ({ user, initializing, login, logout, changePassword }),
    [user, initializing, login, logout, changePassword],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
