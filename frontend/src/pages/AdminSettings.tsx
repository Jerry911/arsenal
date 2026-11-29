import { useEffect, useState } from 'react'
import { api, downloadFile } from '../api'
import { useAuth } from '../auth'
import { Alert, Card, Check, ErrorText, Field, Page, useLoad } from '../components/ui'
import { useI18n } from '../i18n'

interface Settings {
  rangeMode: boolean; registrationOpen: boolean; noticeboardEnabled: boolean; rangeName?: string; rangeAddress?: string; rangeEmail?: string
  rangePhone?: string; privacyContact?: string; dataRetentionMonths: number
}

export default function AdminSettings() {
  const { t } = useI18n()
  const { info, refreshInfo } = useAuth()
  const { data } = useLoad(() => api<Settings>('/api/admin/settings'))
  const [s, setS] = useState<Settings | null>(null)
  const [error, setError] = useState<unknown>(null)
  const [saved, setSaved] = useState(false)
  useEffect(() => { if (data) setS(data) }, [data])
  if (!s) return <Page title={t('admin.settings')}><p className="muted">{t('common.loading')}</p></Page>

  const str = (k: keyof Settings) => ({ value: (s[k] as string | undefined) ?? '', onChange: (e: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => { setS({ ...s, [k]: e.target.value }); setSaved(false) } })
  const save = async () => {
    setError(null)
    try {
      setS(await api<Settings>('/api/admin/settings', { method: 'PUT', body: s }))
      await refreshInfo()
      setSaved(true)
    } catch (err) {
      setError(err)
    }
  }

  return (
    <Page title={t('admin.settings')} actions={<button className="btn primary" onClick={save}>{t('common.save')}</button>}>
      <ErrorText error={error} />
      {saved && <Alert tone="ok">{t('common.saved')}</Alert>}
      <Alert tone={info?.mailEnabled ? 'ok' : 'warn'}>{t('admin.mailStatus', { status: info?.mailEnabled ? t('admin.mailOn') : t('admin.mailOff') })}</Alert>
      <Card>
        <div className="stack">
          <Check checked={s.rangeMode} onChange={(v) => setS({ ...s, rangeMode: v })}>{t('admin.rangeMode')}</Check>
          <Check checked={s.registrationOpen} onChange={(v) => setS({ ...s, registrationOpen: v })}>{t('admin.registrationOpen')}</Check>
          <Check checked={s.noticeboardEnabled} onChange={(v) => setS({ ...s, noticeboardEnabled: v })}>{t('admin.noticeboard')}</Check>
        </div>
        <div className="form-grid" style={{ marginTop: 18 }}>
          <Field label={t('admin.rangeName')}><input {...str('rangeName')} /></Field>
          <Field label={t('admin.rangeEmail')}><input type="email" {...str('rangeEmail')} /></Field>
          <Field label={t('admin.rangePhone')}><input {...str('rangePhone')} /></Field>
          <Field label={t('admin.privacyContact')}><input {...str('privacyContact')} /></Field>
          <Field label={t('admin.rangeAddress')} wide><input {...str('rangeAddress')} /></Field>
          <Field label={t('admin.retention')}>
            <input type="number" min={0} max={240} value={s.dataRetentionMonths} onChange={(e) => setS({ ...s, dataRetentionMonths: Number(e.target.value) })} />
          </Field>
        </div>
      </Card>
      <Card title={t('admin.backup')}>
        <p className="muted">{t('admin.backupText')}</p>
        <button className="btn" onClick={() => downloadFile('/api/admin/backup', 'arsenal-backup.zip').catch(setError)}>{t('admin.backupDownload')}</button>
      </Card>
    </Page>
  )
}
