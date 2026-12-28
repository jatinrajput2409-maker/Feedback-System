import { useEffect } from 'react'
import { BrowserRouter, Navigate, Route, Routes, useLocation } from 'react-router-dom'
import './App.css'
import { AuthProvider } from './auth/AuthProvider'
import { homePathForUser, useAuth } from './auth/useAuth'
import Layout from './components/Layout'
import ProtectedRoute from './components/ProtectedRoute'
import LoginPage from './pages/LoginPage'
import NotFoundPage from './pages/NotFoundPage'
import PublicFeedbackPage from './pages/public/PublicFeedbackPage'
import SuperAdminDashboard from './pages/superadmin/SuperAdminDashboard'
import CollegesPage from './pages/superadmin/CollegesPage'
import AdminsPage from './pages/superadmin/AdminsPage'
import ActivityLogsPage from './pages/superadmin/ActivityLogsPage'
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
          </Route>

          <Route
            path="/admin"
            element={
              <ProtectedRoute role="COLLEGE_ADMIN">
                <Layout area="admin" />
              </ProtectedRoute>
            }
          >
            <Route index element={<AdminDashboard />} />
            <Route path="forms" element={<FormsPage />} />
            <Route path="forms/:formId" element={<FormBuilderPage />} />
            <Route path="responses" element={<ResponsesPage />} />
            <Route path="analytics" element={<AnalyticsPage />} />
            <Route path="reports" element={<ReportsPage />} />
          </Route>

          <Route path="*" element={<NotFoundPage />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  )
}
