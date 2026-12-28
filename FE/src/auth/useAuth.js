import { useContext } from 'react'
import { AuthContext } from './context'

export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) {
    throw new Error('useAuth must be used inside AuthProvider')
  }
  return context
}

export function homePathForUser(user) {
  if (!user) return '/login'
  return user.role === 'SUPER_ADMIN' ? '/superadmin' : '/admin'
}
