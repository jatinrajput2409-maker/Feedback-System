const API_BASE = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/+$/, '')

const ACCESS_KEY = 'fms_access_token'
const REFRESH_KEY = 'fms_refresh_token'

export const SESSION_EXPIRED_EVENT = 'fms:session-expired'

export class ApiError extends Error {
  constructor(message, status = 0, data = null) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.data = data
  }
}

export const tokenStore = {
  getAccess: () => localStorage.getItem(ACCESS_KEY),
  getRefresh: () => localStorage.getItem(REFRESH_KEY),
  set: (accessToken, refreshToken) => {
    if (accessToken) localStorage.setItem(ACCESS_KEY, accessToken)
    if (refreshToken) localStorage.setItem(REFRESH_KEY, refreshToken)
  },
  clear: () => {
    localStorage.removeItem(ACCESS_KEY)
    localStorage.removeItem(REFRESH_KEY)
  },
}

function buildQuery(query) {
  if (!query) return ''
  const params = new URLSearchParams()
  Object.entries(query).forEach(([key, value]) => {
    if (value === undefined || value === null || value === '') return
    params.set(key, String(value))
  })
  const queryString = params.toString()
  return queryString ? `?${queryString}` : ''
}

async function parseBody(response) {
  const text = await response.text()
  if (!text) return null
  try {
    return JSON.parse(text)
  } catch {
    return null
  }
}

let refreshPromise = null

/**
 * Uses the stored refresh token to get a new token pair.
 * All callers that hit a 401 at the same time share one refresh request.
 */
async function refreshTokens() {
  const refreshToken = tokenStore.getRefresh()
  if (!refreshToken) return false

  if (!refreshPromise) {
    refreshPromise = (async () => {
      try {
        const response = await fetch(`${API_BASE}/auth/refresh`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
          body: JSON.stringify({ refreshToken }),
        })
        const payload = await parseBody(response)
        if (!response.ok || !payload?.success || !payload.data?.accessToken) {
          tokenStore.clear()
          return false
        }
        tokenStore.set(payload.data.accessToken, payload.data.refreshToken)
        return true
      } catch {
        tokenStore.clear()
        return false
      } finally {
        refreshPromise = null
      }
    })()
  }
  return refreshPromise
}

function handleSessionExpired() {
  tokenStore.clear()
  window.dispatchEvent(new Event(SESSION_EXPIRED_EVENT))
}

/**
 * Calls the backend and returns the `data` part of the standard API envelope.
 * On 401 it tries one token refresh and then repeats the request.
 */
export async function request(path, { method = 'GET', body, query, auth = true, retry = true } = {}) {
  const headers = { Accept: 'application/json' }
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  if (auth) {
    const accessToken = tokenStore.getAccess()
    if (accessToken) headers.Authorization = `Bearer ${accessToken}`
  }

  let response
  try {
    response = await fetch(`${API_BASE}${path}${buildQuery(query)}`, {
      method,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    })
  } catch {
    throw new ApiError('Cannot reach the server. Check that the backend is running and try again.', 0)
  }

  if (response.status === 401 && auth && retry) {
    const refreshed = await refreshTokens()
    if (refreshed) {
      return request(path, { method, body, query, auth, retry: false })
    }
    const payload = await parseBody(response)
    handleSessionExpired()
    throw new ApiError(payload?.message || 'Your session has expired. Please log in again.', 401)
  }

  const payload = await parseBody(response)
  if (!response.ok || (payload && payload.success === false)) {
    throw new ApiError(payload?.message || `Request failed (${response.status}).`, response.status, payload?.data ?? null)
  }
  return payload ? payload.data : null
}

async function authenticatedBlobFetch(path, query, retry = true) {
  const headers = {}
  const accessToken = tokenStore.getAccess()
  if (accessToken) headers.Authorization = `Bearer ${accessToken}`

  let response
  try {
    response = await fetch(`${API_BASE}${path}${buildQuery(query)}`, { headers })
  } catch {
    throw new ApiError('Cannot reach the server. Check that the backend is running and try again.', 0)
  }

  if (response.status === 401 && retry) {
    const refreshed = await refreshTokens()
    if (refreshed) return authenticatedBlobFetch(path, query, false)
    handleSessionExpired()
    throw new ApiError('Your session has expired. Please log in again.', 401)
  }

  if (!response.ok) {
    const payload = await parseBody(response)
    throw new ApiError(payload?.message || `Request failed (${response.status}).`, response.status)
  }
  return response
}

export async function fetchBlobUrl(path, query) {
  const response = await authenticatedBlobFetch(path, query)
  const blob = await response.blob()
  return URL.createObjectURL(blob)
}

export async function downloadBlob(path, query, fallbackName) {
  const response = await authenticatedBlobFetch(path, query)
  const blob = await response.blob()
  const disposition = response.headers.get('Content-Disposition') || ''
  const match = /filename\*?=(?:UTF-8'')?"?([^";]+)"?/i.exec(disposition)
  const fileName = match ? decodeURIComponent(match[1]) : fallbackName

  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
  return fileName
}

export const authApi = {
  login: (payload) => request('/auth/login', { method: 'POST', body: payload, auth: false }),
  logout: () => request('/auth/logout', { method: 'POST' }),
  me: () => request('/auth/me'),
  changePassword: (payload) => request('/auth/change-password', { method: 'POST', body: payload }),
}

export const publicApi = {
  getForm: (token) => request(`/public/feedback/${encodeURIComponent(token)}`, { auth: false }),
  submit: (token, payload) =>
    request(`/public/feedback/${encodeURIComponent(token)}/submit`, { method: 'POST', body: payload, auth: false }),
}

export const superAdminApi = {
  dashboard: () => request('/superadmin/dashboard'),
  colleges: (query) => request('/superadmin/colleges', { query }),
  college: (id) => request(`/superadmin/colleges/${id}`),
  createCollege: (body) => request('/superadmin/colleges', { method: 'POST', body }),
  updateCollege: (id, body) => request(`/superadmin/colleges/${id}`, { method: 'PUT', body }),
  updateCollegeStatus: (id, status) =>
    request(`/superadmin/colleges/${id}/status`, { method: 'PATCH', body: { status } }),
  deleteCollege: (id) => request(`/superadmin/colleges/${id}`, { method: 'DELETE' }),
  admins: (query) => request('/superadmin/admins', { query }),
  createAdmin: (body) => request('/superadmin/admins', { method: 'POST', body }),
  updateAdmin: (id, body) => request(`/superadmin/admins/${id}`, { method: 'PUT', body }),
  updateAdminStatus: (id, status) =>
    request(`/superadmin/admins/${id}/status`, { method: 'PATCH', body: { status } }),
  resetAdminPassword: (id, newPassword) =>
    request(`/superadmin/admins/${id}/reset-password`, {
      method: 'POST',
      body: newPassword ? { newPassword } : {},
    }),
  activityLogs: (query) => request('/superadmin/activity-logs', { query }),
  accessControl: () => request('/superadmin/access-control'),
  updateAccessControl: (collegeId, modules) =>
    request(`/superadmin/access-control/${collegeId}`, { method: 'PUT', body: { modules } }),
}

export const adminApi = {
  dashboard: () => request('/admin/dashboard'),
  forms: (query) => request('/admin/feedback-forms', { query }),
  form: (id) => request(`/admin/feedback-forms/${id}`),
  createForm: (body) => request('/admin/feedback-forms', { method: 'POST', body }),
  updateForm: (id, body) => request(`/admin/feedback-forms/${id}`, { method: 'PUT', body }),
  deleteForm: (id) => request(`/admin/feedback-forms/${id}`, { method: 'DELETE' }),
  publishForm: (id, published = true) =>
    request(`/admin/feedback-forms/${id}/publish`, { method: 'PATCH', body: { published } }),
  updateFormStatus: (id, status) =>
    request(`/admin/feedback-forms/${id}/status`, { method: 'PATCH', body: { status } }),
  publicLink: (id) => request(`/admin/feedback-forms/${id}/public-link`),
  questions: (formId) => request(`/admin/feedback-forms/${formId}/questions`),
  addQuestion: (formId, body) => request(`/admin/feedback-forms/${formId}/questions`, { method: 'POST', body }),
  updateQuestion: (questionId, body) => request(`/admin/questions/${questionId}`, { method: 'PUT', body }),
  deleteQuestion: (questionId) => request(`/admin/questions/${questionId}`, { method: 'DELETE' }),
  responses: (query) => request('/admin/feedback-responses', { query }),
  formResponses: (formId, query) => request(`/admin/feedback-forms/${formId}/responses`, { query }),
  response: (id) => request(`/admin/feedback-responses/${id}`),
  feedbackSummary: (query) => request('/admin/analytics/feedback-summary', { query }),
  formPerformance: () => request('/admin/analytics/form-performance'),
  fetchQrUrl: (id, size) => fetchBlobUrl(`/admin/feedback-forms/${id}/qr`, { size }),
  downloadQr: (id, size) => downloadBlob(`/admin/feedback-forms/${id}/qr/download`, { size }, `feedback-qr-${id}.png`),
  downloadFormReport: (formId) =>
    downloadBlob(`/admin/reports/feedback/${formId}/pdf`, undefined, `feedback-report-${formId}.pdf`),
  downloadResponsesReport: (query) =>
    downloadBlob('/admin/reports/responses/pdf', query, 'feedback-responses-report.pdf'),
  previewFormReport: (formId) => request(`/admin/reports/feedback/${formId}/preview`),
  previewResponsesReport: (query) => request('/admin/reports/responses/preview', { query }),
}
