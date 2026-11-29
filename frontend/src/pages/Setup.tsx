import { useEffect, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { api } from '../api'
import { useAuth } from '../auth'
import { Alert, Field } from '../components/ui'
import { useI18n } from '../i18n'
import { AuthCard } from './Auth'

export default function Setup() {
  const { t, lang, error: msg } = useI18n()
  const { refreshInfo } = useAuth()
  const navigate = useNavigate()
  const [f, setF] = useState({ setupKey: new URLSearchParams(window.location.hash.slice(1)).get('key') ?? '', email: '', password: '', firstName: '', lastName: '', rangeName: '' })
  const [rangeMode, setRangeMode] = useState(false)
  const [error, setError] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)
  // the desktop launcher passes the key in the URL fragment; remove it from the address bar
  useEffect(() => {
    if (window.location.hash) window.history.replaceState(null, '', window.location.pathname)
  }, [])
  const set = (k: keyof typeof f) => (e: React.ChangeEvent<HTMLInputElement>) => setF({ ...f, [k]: e.target.value })

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await api('/api/setup', { method: 'POST', body: { ...f, language: lang, rangeMode } })
      await refreshInfo()
      navigate('/login', { replace: true })
    } catch (err) {
      setError(err)
    } finally {
      setBusy(false)
    }
  }

  return (
    <AuthCard wide>
      <h1>{t('setup.title')}</h1>
      <p className="tagline">{t('setup.intro')}</p>
      <form onSubmit={submit} className="stack">
        {error ? <Alert tone="bad">{msg(error)}</Alert> : null}
        <Field id="setup-key" label={t('setup.key')}>
          <input className="setup-key" value={f.setupKey} onChange={set('setupKey')} placeholder="XXXX-XXXX-XXXX-XXXX" required autoFocus autoComplete="off" spellCheck={false} />
        </Field>
        <h2 style={{ marginTop: 8 }}>{t('setup.admin')}</h2>
        <div className="grid-2" style={{ gap: 12 }}>
          <Field id="setup-firstname" label={t('auth.firstName')}><input value={f.firstName} onChange={set('firstName')} required /></Field>
          <Field id="setup-lastname" label={t('auth.lastName')}><input value={f.lastName} onChange={set('lastName')} required /></Field>
          <Field id="setup-email" label={t('auth.email')}><input type="email" value={f.email} onChange={set('email')} required autoComplete="username" /></Field>
          <Field id="setup-password" label={t('auth.password')} hint={t('auth.passwordHint')}>
            <input type="password" value={f.password} onChange={set('password')} required minLength={10} autoComplete="new-password" />
          </Field>
        </div>
        <h2 style={{ marginTop: 8 }}>{t('setup.mode')}</h2>
        <div className="choice-list">
          <label className={'choice' + (!rangeMode ? ' selected' : '')}>
            <input id="setup-mode-personal" type="radio" checked={!rangeMode} onChange={() => setRangeMode(false)} />
            <span>{t('setup.modePersonal')}</span>
          </label>
          <label className={'choice' + (rangeMode ? ' selected' : '')}>
            <input id="setup-mode-range" type="radio" checked={rangeMode} onChange={() => setRangeMode(true)} />
            <span>{t('setup.modeRange')}</span>
          </label>
        </div>
        {rangeMode && (
          <Field id="setup-range-name" label={t('setup.rangeName')}><input value={f.rangeName} onChange={set('rangeName')} required /></Field>
        )}
        <button id="setup-submit" className="btn primary full" disabled={busy}>{t('setup.title')}</button>
      </form>
    </AuthCard>
  )
}
