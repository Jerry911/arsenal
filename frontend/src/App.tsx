import { useEffect, useState, type ReactNode } from 'react'
import { Navigate, NavLink, Route, Routes, useLocation, useNavigate } from 'react-router'
import { api, type Lang, type SessionUser } from './api'
import { isAdmin, isStaff, useAuth } from './auth'
import { Modal } from './components/ui'
import { useI18n, type TKey } from './i18n'
import AdminSettings from './pages/AdminSettings'
import AdminTemplates from './pages/AdminTemplates'
import AdminUsers from './pages/AdminUsers'
import Dashboard from './pages/Dashboard'
import Licences from './pages/Licences'
import { Login, Register } from './pages/Auth'
import Model4 from './pages/Model4'
import Privacy from './pages/Privacy'
import ProfilePage from './pages/Profile'
import RangePage from './pages/Range'
import Setup from './pages/Setup'
import StaffDesk from './pages/StaffDesk'
import StaffEmail from './pages/StaffEmail'
import Weapons from './pages/Weapons'
import AmmoPage from './pages/Ammo'
import Board from './pages/Board'
import Exam from './pages/Exam'
import Household from './pages/Household'
import LogPage from './pages/Log'
import Messages from './pages/Messages'
import { EfpPage, Model9Page } from './pages/OtherForms'

export default function App() {
  const { user, info, loading } = useAuth()
  const location = useLocation()

  if (loading || !info) return <div className="splash"><Logo /></div>

  if (info.setupRequired && location.pathname !== '/setup') return <Navigate to="/setup" replace />

  return (
    <Routes>
      <Route path="/setup" element={info.setupRequired ? <Setup /> : <Navigate to="/login" replace />} />
      <Route path="/login" element={user ? <Navigate to="/" replace /> : <Login />} />
      <Route path="/register" element={user ? <Navigate to="/profile" replace /> : <Register />} />
      <Route path="/privacy" element={user ? <Shell><Privacy /></Shell> : <PublicShell><Privacy /></PublicShell>} />
      <Route path="/exam" element={user ? <Shell><Exam /></Shell> : <PublicShell><Exam /></PublicShell>} />
      <Route path="/*" element={user ? <Shell><PrivateRoutes /></Shell> : <Navigate to="/login" replace state={{ from: location.pathname }} />} />
    </Routes>
  )
}

function PrivateRoutes() {
  const { user, info } = useAuth()
  return (
    <Routes>
      <Route index element={<Dashboard />} />
      <Route path="weapons" element={<Weapons />} />
      <Route path="licences" element={<Licences />} />
      <Route path="model4" element={<Model4 />} />
      <Route path="model9" element={<Model9Page />} />
      <Route path="efp" element={<EfpPage />} />
      <Route path="ammo" element={<AmmoPage />} />
      <Route path="log" element={<LogPage />} />
      <Route path="household" element={<Household />} />
      {info?.noticeboardEnabled && <Route path="board" element={<Board />} />}
      {info?.noticeboardEnabled && <Route path="messages" element={<Messages />} />}
      <Route path="profile" element={<ProfilePage />} />
      {info?.rangeMode && <Route path="range" element={<RangePage />} />}
      {info?.rangeMode && isStaff(user) && <Route path="staff" element={<StaffDesk />} />}
      {info?.rangeMode && isStaff(user) && <Route path="staff/email" element={<StaffEmail />} />}
      {isAdmin(user) && <Route path="admin/users" element={<AdminUsers />} />}
      {isAdmin(user) && <Route path="admin/settings" element={<AdminSettings />} />}
      {isAdmin(user) && <Route path="admin/templates" element={<AdminTemplates />} />}
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  )
}

export function Logo({ small }: { small?: boolean }) {
  return (
    <span className={'logo' + (small ? ' small' : '')}>
      <svg viewBox="0 0 64 64" aria-hidden="true">
        <circle cx="32" cy="32" r="21" fill="none" stroke="currentColor" strokeWidth="4" />
        <circle cx="32" cy="32" r="10" fill="none" stroke="currentColor" strokeWidth="4" />
        <circle cx="32" cy="32" r="3" fill="currentColor" />
        <path d="M32 4v10M32 50v10M4 32h10M50 32h10" stroke="currentColor" strokeWidth="4" />
      </svg>
      <span>Arsenal</span>
    </span>
  )
}

export function LangSwitch() {
  const { lang, setLang } = useI18n()
  const { user, setUser } = useAuth()
  const change = async (l: Lang) => {
    setLang(l)
    if (user) {
      // remember the language in the profile (used for e-mails and the Model 4)
      try {
        const me = await api<{ profile: Record<string, unknown> }>('/api/me')
        await api('/api/me', { method: 'PUT', body: { ...me.profile, language: l } })
        setUser({ ...user, language: l } as SessionUser)
      } catch {
        /* ignore */
      }
    }
  }
  return (
    <div className="lang-switch" role="group" aria-label="language">
      {(['nl', 'fr', 'en'] as Lang[]).map((l) => (
        <button key={l} id={'lang-' + l} className={l === lang ? 'active' : ''} onClick={() => change(l)}>
          {l.toUpperCase()}
        </button>
      ))}
    </div>
  )
}

function PublicShell({ children }: { children: ReactNode }) {
  return (
    <div className="public-shell">
      <header className="public-head">
        <Logo />
        <LangSwitch />
      </header>
      <main className="public-main">{children}</main>
    </div>
  )
}

function Shell({ children }: { children: ReactNode }) {
  const { user, info, logout } = useAuth()
  const { t } = useI18n()
  const [open, setOpen] = useState(false)
  const navigate = useNavigate()
  const [counts, setCounts] = useState({ unreadMessages: 0, newWishMatches: 0 })
  useEffect(() => {
    if (!info?.noticeboardEnabled) return
    const load = () => api<typeof counts>('/api/notifications').then(setCounts, () => {})
    load()
    const h = setInterval(load, 60_000)
    return () => clearInterval(h)
  }, [info?.noticeboardEnabled])
  const link = (to: string, key: TKey, end = false, badge = 0) => (
    <NavLink id={'nav-' + (to === '/' ? 'dashboard' : to.slice(1).replace(/\//g, '-'))} to={to} end={end} onClick={() => setOpen(false)}>
      {t(key)}{badge > 0 && <span className="nav-badge">{badge}</span>}
    </NavLink>
  )
  return (
    <div className={'shell' + (open ? ' nav-open' : '')}>
      <aside className="sidebar">
        <div className="sidebar-top">
          <Logo />
          {info?.rangeMode && info.rangeName && <div className="range-name">{info.rangeName}</div>}
        </div>
        <nav>
          <div className="nav-section">{t('nav.sectionMe')}</div>
          {link('/', 'nav.dashboard', true)}
          {link('/weapons', 'nav.weapons')}
          {link('/licences', 'nav.licences')}
          {link('/ammo', 'nav.ammo')}
          {link('/log', 'nav.log')}
          {info?.rangeMode && link('/range', 'nav.range')}
          {link('/household', 'nav.household')}
          {link('/profile', 'nav.profile')}
          <div className="nav-section">{t('nav.sectionForms')}</div>
          {link('/model4', 'nav.model4')}
          {link('/model9', 'nav.model9')}
          {link('/efp', 'nav.efp')}
          {link('/exam', 'nav.exam')}
          {info?.noticeboardEnabled && (
            <>
              <div className="nav-section">{t('nav.sectionCommunity')}</div>
              {link('/board', 'nav.board', false, counts.newWishMatches)}
              {link('/messages', 'nav.messages', false, counts.unreadMessages)}
            </>
          )}
          {info?.rangeMode && isStaff(user) && (
            <>
              <div className="nav-section">{t('nav.sectionRange')}</div>
              {link('/staff', 'nav.staff', true)}
              {link('/staff/email', 'nav.email')}
            </>
          )}
          {isAdmin(user) && (
            <>
              <div className="nav-section">{t('nav.sectionAdmin')}</div>
              {link('/admin/users', 'nav.adminUsers')}
              {link('/admin/templates', 'nav.adminTemplates')}
              {link('/admin/settings', 'nav.adminSettings')}
            </>
          )}
        </nav>
        <div className="sidebar-foot">
          <div className="who">
            <strong>{user?.firstName} {user?.lastName}</strong>
            <span>{user?.email}</span>
          </div>
          <LangSwitch />
          <div className="foot-links">
            <NavLink to="/privacy" onClick={() => setOpen(false)}>{t('nav.privacy')}</NavLink>
            <button id="logout" className="link" onClick={async () => { await logout(); navigate('/login') }}>{t('nav.logout')}</button>
          </div>
          <div className="free-badge" title={t('free.line')}>♥ {t('free.badge')}</div>
          <div className="version">Arsenal {info?.version} · GPL-3.0</div>
        </div>
      </aside>
      <div className="topbar">
        <button id="menu-toggle" className="icon-btn" onClick={() => setOpen(!open)} aria-label="menu">☰</button>
        <Logo small />
      </div>
      <main className="content" onClick={() => open && setOpen(false)}>
        {children}
      </main>
      <PrivacyGate />
    </div>
  )
}

/** Accounts created by an administrator must accept the privacy statement at first sign-in. */
function PrivacyGate() {
  const { user, setUser } = useAuth()
  const { t } = useI18n()
  const location = useLocation()
  if (!user || user.privacyAccepted || location.pathname === '/privacy') return null
  const accept = async () => {
    await api('/api/me/privacy-consent', { method: 'POST' })
    setUser({ ...user, privacyAccepted: true })
  }
  return (
    <Modal title={t('consent.title')} onClose={() => {}} footer={
      <>
        <NavLink className="btn ghost" to="/privacy">{t('auth.readPrivacy')}</NavLink>
        <button id="privacy-accept" className="btn primary" onClick={accept}>{t('consent.accept')}</button>
      </>
    }>
      <p>{t('consent.privacyText')}</p>
    </Modal>
  )
}
