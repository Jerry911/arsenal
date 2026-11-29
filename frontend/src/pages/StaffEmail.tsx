import { useState } from 'react'
import { api } from '../api'
import { useAuth } from '../auth'
import { Alert, Card, ErrorText, Field, Page } from '../components/ui'
import { useI18n, type TKey } from '../i18n'

const AUDIENCES = ['OPTED_IN', 'ALL', 'PRESENT', 'EXPIRING'] as const

export default function StaffEmail() {
  const { t } = useI18n()
  const { info } = useAuth()
  const [audience, setAudience] = useState<(typeof AUDIENCES)[number]>('OPTED_IN')
  const [subject, setSubject] = useState('')
  const [body, setBody] = useState('')
  const [result, setResult] = useState<{ recipients: number; sent: number; mailEnabled: boolean } | null>(null)
  const [error, setError] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)

  const send = async () => {
    setBusy(true)
    setError(null)
    setResult(null)
    try {
      setResult(await api('/api/range/staff/email', { method: 'POST', body: { audience, subject, body } }))
    } catch (err) {
      setError(err)
    } finally {
      setBusy(false)
    }
  }

  return (
    <Page title={t('mail.title')}>
      {!info?.mailEnabled && <Alert tone="warn">{t('admin.mailStatus', { status: t('admin.mailOff') })}</Alert>}
      <Card>
        <div className="stack">
          <h3>{t('mail.audience')}</h3>
          <div className="choice-list">
            {AUDIENCES.map((a) => (
              <label key={a} className={'choice' + (audience === a ? ' selected' : '')}>
                <input type="radio" checked={audience === a} onChange={() => setAudience(a)} />
                <span>{t(('mail.aud.' + a) as TKey)}</span>
              </label>
            ))}
          </div>
          {audience === 'ALL' && <Alert tone="info">{t('mail.allInfo')}</Alert>}
          <Field label={t('mail.subject')}><input value={subject} onChange={(e) => setSubject(e.target.value)} /></Field>
          <Field label={t('mail.body')}><textarea value={body} onChange={(e) => setBody(e.target.value)} style={{ minHeight: 200 }} /></Field>
          <ErrorText error={error} />
          {result && (
            <Alert tone={result.mailEnabled ? 'ok' : 'warn'}>
              {result.mailEnabled ? t('mail.result', { sent: result.sent, n: result.recipients }) : t('mail.disabled', { n: result.recipients })}
            </Alert>
          )}
          <div className="form-actions">
            <button className="btn primary" disabled={busy || !subject.trim() || !body.trim()} onClick={send}>{t('mail.send')}</button>
          </div>
        </div>
      </Card>
    </Page>
  )
}
