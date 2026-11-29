import { useState, type FormEvent } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'
import { api, type SessionUser } from '../api'
import { LangSwitch, Logo } from '../App'
import { useAuth } from '../auth'
import { Alert, Check, Field } from '../components/ui'
import { useI18n } from '../i18n'

export function AuthCard({ children, wide }: { children: React.ReactNode; wide?: boolean }) {
  return (
    <div className="auth-wrap">
      <div className={'auth-card' + (wide ? ' wide' : '')}>
        <div className="head">
          <Logo />
          <LangSwitch />
        </div>
        {children}
      </div>
    </div>
  )
}

export function Login() {
  const { t, error: msg } = useI18n()
  const { setUser, info } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      setUser(await api<SessionUser>('/api/auth/login', { method: 'POST', body: { email, password } }))
      navigate((location.state as { from?: string } | null)?.from ?? '/', { replace: true })
    } catch (err) {
      setError(err)
    } finally {
      setBusy(false)
    }
  }

  return (
    <AuthCard>
      <h1>{t('auth.login')}</h1>
      <p className="tagline">{info?.rangeName ?? t('app.tagline')}</p>
      <form onSubmit={submit} className="stack">
        {error ? <Alert tone="bad">{msg(error)}</Alert> : null}
        <Field id="login-email" label={t('auth.email')}>
          <input type="email" autoComplete="username" value={email} onChange={(e) => setEmail(e.target.value)} required autoFocus />
        </Field>
        <Field id="login-password" label={t('auth.password')}>
          <input type="password" autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} required />
        </Field>
        <button id="login-submit" className="btn primary full" disabled={busy}>{t('auth.login')}</button>
      </form>
      <div className="switch">
        {info?.registrationOpen ? (
          <>
            {t('auth.noAccount')} <Link id="link-register" to="/register">{t('auth.register')}</Link>
          </>
        ) : (
          t('auth.registrationClosed')
        )}
        <div style={{ marginTop: 8 }}>
          <Link to="/privacy">{t('nav.privacy')}</Link> · <Link to="/exam">{t('nav.exam')}</Link>
        </div>
      </div>
      <div className="free-note"><strong>{t('free.badge')}.</strong> {t('free.line')}</div>
    </AuthCard>
  )
}

export function Register() {
  const { t, lang, error: msg } = useI18n()
  const { setUser, info } = useAuth()
  const navigate = useNavigate()
  const [form, setForm] = useState({ email: '', password: '', firstName: '', lastName: '' })
  const [privacy, setPrivacy] = useState(false)
  const [range, setRange] = useState(false)
  const [error, setError] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)
  const set = (k: keyof typeof form) => (e: React.ChangeEvent<HTMLInputElement>) => setForm({ ...form, [k]: e.target.value })

  if (info && !info.registrationOpen) {
    return (
      <AuthCard>
        <Alert tone="info">{t('auth.registrationClosed')}</Alert>
        <div className="switch"><Link to="/login">{t('auth.login')}</Link></div>
      </AuthCard>
    )
  }

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      const u = await api<SessionUser>('/api/auth/register', {
        method: 'POST',
        body: { ...form, language: lang, acceptPrivacy: privacy, acceptRangeSharing: range },
      })
      setUser(u)
      navigate('/profile')
    } catch (err) {
      setError(err)
    } finally {
      setBusy(false)
    }
  }

  return (
    <AuthCard>
      <h1>{t('auth.register')}</h1>
      <p className="tagline">{t('app.tagline')}</p>
      <form onSubmit={submit} className="stack">
        {error ? <Alert tone="bad">{msg(error)}</Alert> : null}
        <div className="grid-2" style={{ gap: 12 }}>
          <Field id="register-firstname" label={t('auth.firstName')}><input value={form.firstName} onChange={set('firstName')} required autoComplete="given-name" /></Field>
          <Field id="register-lastname" label={t('auth.lastName')}><input value={form.lastName} onChange={set('lastName')} required autoComplete="family-name" /></Field>
        </div>
        <Field id="register-email" label={t('auth.email')}><input type="email" value={form.email} onChange={set('email')} required autoComplete="email" /></Field>
        <Field id="register-password" label={t('auth.password')} hint={t('auth.passwordHint')}>
          <input type="password" value={form.password} onChange={set('password')} required minLength={10} autoComplete="new-password" />
        </Field>
        <Check id="register-privacy" checked={privacy} onChange={setPrivacy}>
          {t('auth.acceptPrivacy')} <Link to="/privacy" target="_blank">{t('auth.readPrivacy')}</Link>
        </Check>
        {info?.rangeMode && (
          <Check id="register-range" checked={range} onChange={setRange}>{t('auth.acceptRange', { range: info.rangeName ?? 'de schietstand' })}</Check>
        )}
        <button id="register-submit" className="btn primary full" disabled={busy || !privacy || (!!info?.rangeMode && !range)}>{t('auth.register')}</button>
      </form>
      <div className="switch">
        {t('auth.haveAccount')} <Link to="/login">{t('auth.login')}</Link>
      </div>
    </AuthCard>
  )
}
