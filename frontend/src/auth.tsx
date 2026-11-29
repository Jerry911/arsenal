import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react'
import { api, ensureCsrf, setUnauthorizedHandler, type PublicInfo, type SessionUser } from './api'
import { useI18n } from './i18n'

interface AuthState {
  user: SessionUser | null
  info: PublicInfo | null
  loading: boolean
  refresh: () => Promise<void>
  refreshInfo: () => Promise<void>
  setUser: (u: SessionUser | null) => void
  logout: () => Promise<void>
}

const Ctx = createContext<AuthState | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUserState] = useState<SessionUser | null>(null)
  const [info, setInfo] = useState<PublicInfo | null>(null)
  const [loading, setLoading] = useState(true)
  const { setLang } = useI18n()

  const setUser = useCallback(
    (u: SessionUser | null) => {
      setUserState(u)
      if (u) setLang(u.language)
    },
    [setLang],
  )

  const refreshInfo = useCallback(async () => {
    setInfo(await api<PublicInfo>('/api/public/info'))
  }, [])

  const refresh = useCallback(async () => {
    try {
      setUser(await api<SessionUser>('/api/auth/me'))
    } catch {
      setUserState(null)
    }
  }, [setUser])

  useEffect(() => {
    setUnauthorizedHandler(() => setUserState(null))
    Promise.all([ensureCsrf(), refreshInfo(), refresh()]).finally(() => setLoading(false))
  }, [refresh, refreshInfo])

  const logout = useCallback(async () => {
    try {
      await api('/api/auth/logout', { method: 'POST' })
    } finally {
      setUserState(null)
    }
  }, [])

  return (
    <Ctx.Provider value={{ user, info, loading, refresh, refreshInfo, setUser, logout }}>{children}</Ctx.Provider>
  )
}

export function useAuth() {
  const c = useContext(Ctx)
  if (!c) throw new Error('AuthProvider missing')
  return c
}

export const isStaff = (u: SessionUser | null) => u?.role === 'STAFF' || u?.role === 'ADMIN'
export const isAdmin = (u: SessionUser | null) => u?.role === 'ADMIN'
