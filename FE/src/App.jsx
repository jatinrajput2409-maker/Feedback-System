import { useEffect } from 'react'
import { BrowserRouter, Navigate, Route, Routes, useLocation } from 'react-router-dom'
import './App.css'
import { AuthProvider } from './auth/AuthProvider'
import { homePathForUser, useAuth } from './auth/useAuth'
import { enabledModulesFor, firstAdminPath } from './lib/modules'
import Layout from './components/Layout'
import ProtectedRoute from './components/ProtectedRoute'
import LoginPage from './pages/LoginPage'
import NotFoundPage from './pages/NotFoundPage'
import PublicFeedbackPage from './pages/public/PublicFeedbackPage'
import SuperAdminDashboard from './pages/superadmin/SuperAdminDashboard'
import CollegesPage from './pages/superadmin/CollegesPage'
import AdminsPage from './pages/superadmin/AdminsPage'
import ActivityLogsPage from './pages/superadmin/ActivityLogsPage'
import AccessControlPage from './pages/superadmin/AccessControlPage'
import AdminDashboard from './pages/admin/AdminDashboard'
import FormsPage from './pages/admin/FormsPage'
import FormBuilderPage from './pages/admin/FormBuilderPage'
import ResponsesPage from './pages/admin/ResponsesPage'
import AnalyticsPage from './pages/admin/AnalyticsPage'
import ReportsPage from './pages/admin/ReportsPage'

function RootRedirect() {
  const { user, initializing } = useAuth()
  if (initializing) {
    return (
      <div className="full-page-loading" role="status">
        <span className="spinner" aria-hidden="true" />
        <span>Loading…</span>
      </div>
    )
  }
  return <Navigate to={user ? homePathForUser(user) : '/login'} replace />
}

function AdminModulePage({ module, children }) {
  const { user } = useAuth()
  const allowed = enabledModulesFor(user)
  if (allowed.includes(module)) return children
  const fallback = firstAdminPath(user)
  if (fallback) return <Navigate to={fallback} replace />
  return (
    <div className="card">
      <div className="empty">
        No modules are enabled for your college yet. Contact the platform administrator.
      </div>
    </div>
  )
}

function ScrollToTop() {
  const { pathname } = useLocation()
  useEffect(() => {
    window.scrollTo({ top: 0 })
  }, [pathname])
  return null
}

const routerBase = import.meta.env.BASE_URL.replace(/\/$/, '') || '/'

export default function App() {
  return (
    <BrowserRouter basename={routerBase}>
      <AuthProvider>
        <ScrollToTop />
        <Routes>
          <Route path="/" element={<RootRedirect />} />
          <Route path="/login" element={<LoginPage />} />
          <Route path="/feedback/:token" element={<PublicFeedbackPage />} />

          <Route
            path="/superadmin"
            element={
              <ProtectedRoute role="SUPER_ADMIN">
                <Layout area="superadmin" />
              </ProtectedRoute>
            }
          >
            <Route index element={<SuperAdminDashboard />} />
            <Route path="colleges" element={<CollegesPage />} />
            <Route path="admins" element={<AdminsPage />} />
            <Route path="logs" element={<ActivityLogsPage />} />
            <Route path="access-control" element={<AccessControlPage />} />
          </Route>

          <Route
            path="/admin"
            element={
              <ProtectedRoute role="COLLEGE_ADMIN">
                <Layout area="admin" />
              </ProtectedRoute>
            }
          >
            <Route
              index
              element={
                <AdminModulePage module="dashboard">
                  <AdminDashboard />
                </AdminModulePage>
              }
            />
            <Route
              path="forms"
              element={
                <AdminModulePage module="forms">
                  <FormsPage />
                </AdminModulePage>
              }
            />
            <Route
              path="forms/:formId"
              element={
                <AdminModulePage module="forms">
                  <FormBuilderPage />
                </AdminModulePage>
              }
            />
            <Route
              path="responses"
              element={
                <AdminModulePage module="responses">
                  <ResponsesPage />
                </AdminModulePage>
              }
            />
            <Route
              path="analytics"
              element={
                <AdminModulePage module="analytics">
                  <AnalyticsPage />
                </AdminModulePage>
              }
            />
            <Route
              path="reports"
              element={
                <AdminModulePage module="reports">
                  <ReportsPage />
                </AdminModulePage>
              }
            />
          </Route>

          <Route path="*" element={<NotFoundPage />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  )
}
