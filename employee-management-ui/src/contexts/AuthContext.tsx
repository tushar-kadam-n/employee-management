import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { getCurrentUser, login as loginRequest, logout as logoutRequest, refreshSession } from '../services/auth'
import { setAccessToken } from '../services/api'
import type { CurrentUser } from '../types/auth'

interface AuthContextValue {
  user: CurrentUser | null
  loading: boolean
  login: (email: string, password: string) => Promise<void>
  logout: () => Promise<void>
  updateUser: (user: CurrentUser) => void
}

const AuthContext = createContext<AuthContextValue | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<CurrentUser | null>(null)
  const [loading, setLoading] = useState(true)
  const bootstrapStarted = useRef(false)

  useEffect(() => {
    const onUnauthorized = () => { setAccessToken(null); setUser(null); setLoading(false) }
    const onRestored = (event: Event) => setUser((event as CustomEvent<CurrentUser>).detail)
    window.addEventListener('ems:unauthorized', onUnauthorized)
    window.addEventListener('ems:session-restored', onRestored)
    if (!bootstrapStarted.current) {
      bootstrapStarted.current = true
      void refreshSession().then(async response => {
        setAccessToken(response.accessToken)
        setUser(await getCurrentUser())
      }).catch(() => { setAccessToken(null); setUser(null) }).finally(() => setLoading(false))
    }
    return () => {
      window.removeEventListener('ems:unauthorized', onUnauthorized)
      window.removeEventListener('ems:session-restored', onRestored)
    }
  }, [])

  const login = useCallback(async (email: string, password: string) => {
    setLoading(true)
    try {
      const response = await loginRequest(email, password)
      setAccessToken(response.accessToken)
      setUser(response.user)
    } finally { setLoading(false) }
  }, [])
  const logout = useCallback(async () => {
    try { if (user) await logoutRequest() } catch { /* Clear local auth even if the server is unavailable. */ }
    setAccessToken(null)
    setUser(null)
  }, [user])
  const updateUser = useCallback((nextUser: CurrentUser) => setUser(nextUser), [])
  const value = useMemo<AuthContextValue>(() => ({ user, loading, login, logout, updateUser }), [user, loading, login, logout, updateUser])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) throw new Error('useAuth must be used inside AuthProvider')
  return context
}
