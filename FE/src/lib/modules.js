export const ADMIN_MODULES = [
  { key: 'dashboard', label: 'Dashboard', icon: '▦', to: '/admin', end: true },
  { key: 'forms', label: 'Feedback Forms', icon: '📝', to: '/admin/forms' },
  { key: 'responses', label: 'Responses', icon: '📥', to: '/admin/responses' },
  { key: 'analytics', label: 'Analytics', icon: '📊', to: '/admin/analytics' },
  { key: 'reports', label: 'PDF Reports', icon: '📄', to: '/admin/reports' },
]

export const ALL_MODULE_KEYS = ADMIN_MODULES.map((module) => module.key)

/**
 * Returns the module keys the user can see.
 * Super admins and users without an explicit list get every module.
 */
export function enabledModulesFor(user) {
  if (!user || user.role === 'SUPER_ADMIN') return ALL_MODULE_KEYS
  if (!Array.isArray(user.enabledModules)) return ALL_MODULE_KEYS
  return user.enabledModules.filter((key) => ALL_MODULE_KEYS.includes(key))
}

export function firstAdminPath(user) {
  const allowed = enabledModulesFor(user)
  const first = ADMIN_MODULES.find((module) => allowed.includes(module.key))
  return first ? first.to : null
}
