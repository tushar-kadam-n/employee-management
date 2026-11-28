import { BrowserRouter, Navigate, Outlet, Route, Routes, useLocation } from 'react-router-dom'
import type { ReactNode } from 'react'
import { AppLayout } from '../layouts/AppLayout'
import { AttendancePage } from '../pages/AttendancePage'
import { DashboardPage } from '../pages/DashboardPage'
import { DepartmentsPage } from '../pages/DepartmentsPage'
import { DesignationsPage } from '../pages/DesignationsPage'
import { EmployeeDetailPage, EmployeesPage } from '../pages/EmployeesPage'
import { LeavePage } from '../pages/LeavePage'
import { LoginPage } from '../pages/LoginPage'
import { ProfilePage } from '../pages/ProfilePage'
import { SettingsPage } from '../pages/SettingsPage'
import { useAuth } from '../contexts/AuthContext'
import type { UserRole } from '../types/auth'

function homeFor(role: UserRole) { return role === 'EMPLOYEE' ? '/profile' : role === 'MANAGER' ? '/employees' : '/' }

function RequireAuth() {
  const { user } = useAuth()
  const location = useLocation()
  return user ? <Outlet /> : <Navigate to="/login" replace state={{ from: location.pathname }} />
}

function RoleRoute({ roles, children }: { roles: UserRole[]; children: ReactNode }) {
  const { user } = useAuth()
  return user && roles.includes(user.role) ? children : <Navigate to={homeFor(user?.role ?? 'EMPLOYEE')} replace />
}

function LoginRoute() {
  const { user } = useAuth()
  return user ? <Navigate to={homeFor(user.role)} replace /> : <LoginPage />
}

export function AppRoutes() {
  return <BrowserRouter><Routes>
    <Route path="/login" element={<LoginRoute />} />
    <Route element={<RequireAuth />}>
      <Route element={<AppLayout />}>
        <Route index element={<RoleRoute roles={['ADMIN', 'HR']}><DashboardPage /></RoleRoute>} />
        <Route path="employees" element={<RoleRoute roles={['ADMIN', 'HR', 'MANAGER']}><EmployeesPage /></RoleRoute>} />
        <Route path="employees/:id" element={<RoleRoute roles={['ADMIN', 'HR', 'MANAGER']}><EmployeeDetailPage /></RoleRoute>} />
        <Route path="departments" element={<RoleRoute roles={['ADMIN', 'HR', 'MANAGER']}><DepartmentsPage /></RoleRoute>} />
        <Route path="designations" element={<RoleRoute roles={['ADMIN', 'HR', 'MANAGER']}><DesignationsPage /></RoleRoute>} />
        <Route path="attendance" element={<AttendancePage />} />
        <Route path="leave" element={<LeavePage />} />
        <Route path="profile" element={<ProfilePage />} />
        <Route path="settings" element={<SettingsPage />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Route>
  </Routes></BrowserRouter>
}
