import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router'
import { api, downloadFile, PROVINCES, type Profile, type SessionUser } from '../api'
import { useAuth } from '../auth'
import { Alert, Card, Check, clean, ErrorText, Field, Modal, Page, useLoad } from '../components/ui'
import { useI18n } from '../i18n'

export default function ProfilePage() {
  const { t, province, setLang, dateTime, error: msg } = useI18n()
  const { user, setUser, info } = useAuth()
  const navigate = useNavigate()
  const { data, reload } = useLoad(() => api<{ profile: Profile }>('/api/me'))
  const [p, setP] = useState<Profile | null>(null)
  const [error, setError] = useState<unknown>(null)
  const [saved, setSaved] = useState(false)
  const [pw, setPw] = useState({ currentPassword: '', newPassword: '' })
  const [pwMsg, setPwMsg] = useState<{ ok: boolean; text: string } | null>(null)
  const [deleting, setDeleting] = useState(false)
  const [importMsg, setImportMsg] = useState<string | null>(null)

  useEffect(() => {
    if (data) setP(data.profile)
  }, [data])

  if (!p) return <Page title={t('profile.title')}><p className="muted">{t('common.loading')}</p></Page>

  const str = (k: keyof Profile) => ({
    value: (p[k] as string | null | undefined) ?? '',
    onChange: (ev: React.ChangeEvent<HTMLInputElement>) => { setP({ ...p, [k]: ev.target.value }); setSaved(false) },
  })

  const save = async () => {
    setError(null)
    try {
      const saved = await api<Profile>('/api/me', { method: 'PUT', body: clean(p) })
      setP(saved)
      setSaved(true)
      setLang(saved.language)
      if (user) setUser({ ...user, email: saved.email, firstName: saved.firstName, lastName: saved.lastName, language: saved.language })
    } catch (err) {
      setError(err)
    }
  }

  const changePassword = async () => {
    try {
      await api('/api/me/password', { method: 'POST', body: pw })
      setPw({ currentPassword: '', newPassword: '' })
      setPwMsg({ ok: true, text: t('profile.passwordChanged') })
    } catch (err) {
      setPwMsg({ ok: false, text: msg(err) })
    }
  }

  const toggleRangeConsent = async (accepted: boolean) => {
    await api('/api/me/range-consent', { method: 'POST', body: { accepted } })
    if (user) setUser({ ...user, rangeSharingAccepted: accepted } as SessionUser)
    reload()
  }

  const rangeName = info?.rangeName ?? 'de schietstand'

  return (
    <Page title={t('profile.title')} actions={<button id="profile-save" className="btn primary" onClick={save}>{t('common.save')}</button>}>
      <ErrorText error={error} />
      {saved && <Alert id="profile-saved" tone="ok">{t('common.saved')}</Alert>}
      <Card title={t('profile.identity')}>
        <div className="form-grid">
          <Field label={t('auth.firstName')}><input {...str('firstName')} /></Field>
          <Field label={t('auth.lastName')}><input {...str('lastName')} /></Field>
          <Field id="profile-birthdate" label={t('profile.birthDate')}><input type="date" {...str('birthDate')} /></Field>
          <Field id="profile-birthplace" label={t('profile.birthPlace')}><input {...str('birthPlace')} /></Field>
          <Field id="profile-national-number" label={t('profile.nationalNumber')} hint={t('profile.nationalNumberHint')}>
            <input {...str('nationalNumber')} placeholder="00.00.00-000.00" className="mono" />
          </Field>
          <Field id="profile-nationality" label={t('profile.nationality')}><input {...str('nationality')} /></Field>
          <Field label={t('profile.profession')}><input {...str('profession')} /></Field>
        </div>
      </Card>
      <div className="grid-2">
        <Card title={t('profile.address')}>
          <div className="form-grid" style={{ gridTemplateColumns: '2fr 1fr 1fr' }}>
            <Field id="profile-street" label={t('profile.street')}><input {...str('street')} autoComplete="address-line1" /></Field>
            <Field id="profile-house-number" label={t('profile.houseNumber')}><input {...str('houseNumber')} /></Field>
            <Field label={t('profile.box')}><input {...str('box')} /></Field>
          </div>
          <div className="form-grid" style={{ marginTop: 14, gridTemplateColumns: '1fr 2fr' }}>
            <Field id="profile-postal-code" label={t('profile.postalCode')}><input {...str('postalCode')} autoComplete="postal-code" /></Field>
            <Field id="profile-city" label={t('profile.city')}><input {...str('city')} autoComplete="address-level2" /></Field>
            <Field label={t('profile.country')}><input {...str('country')} /></Field>
            <Field label={t('profile.province')}>
              <select value={p.province ?? ''} onChange={(ev) => setP({ ...p, province: (ev.target.value || null) as Profile['province'] })}>
                <option value="">{t('profile.provinceAuto')}</option>
                {PROVINCES.map((c) => <option key={c} value={c}>{province(c)}</option>)}
              </select>
            </Field>
          </div>
        </Card>
        <Card title={t('profile.contact')}>
          <div className="stack">
            <Field label={t('auth.email')}><input type="email" {...str('email')} /></Field>
            <div className="grid-2" style={{ gap: 14 }}>
              <Field label={t('profile.phone')}><input type="tel" {...str('phone')} /></Field>
              <Field id="profile-mobile" label={t('profile.mobile')}><input type="tel" {...str('mobile')} /></Field>
            </div>
          </div>
        </Card>
      </div>
      <Card title={t('profile.prefs')}>
        <div className="stack">
          <Field label={t('profile.language')}>
            <select value={p.language} onChange={(ev) => setP({ ...p, language: ev.target.value as Profile['language'] })} style={{ maxWidth: 220 }}>
              <option value="nl">Nederlands</option>
              <option value="fr">Français</option>
              <option value="en">English</option>
            </select>
          </Field>
          <Check checked={p.reminderEmails} onChange={(v) => setP({ ...p, reminderEmails: v })}>{t('profile.reminders')}</Check>
          {info?.rangeMode && p.rangeSharingAcceptedAt && (
            <Check checked={p.rangeEmails} onChange={(v) => setP({ ...p, rangeEmails: v })}>{t('profile.rangeEmails')}</Check>
          )}
        </div>
        <div className="form-actions"><button className="btn primary" onClick={save}>{t('common.save')}</button></div>
      </Card>

      {info?.rangeMode && (
        <Card title={t('profile.rangeConsent')}>
          {p.rangeSharingAcceptedAt ? (
            <div className="row">
              <span>{t('profile.rangeConsentOn', { range: rangeName, date: dateTime(p.rangeSharingAcceptedAt) })}</span>
              <span className="spacer" />
              <button className="btn danger sm" onClick={() => toggleRangeConsent(false)}>{t('consent.withdraw')}</button>
            </div>
          ) : (
            <div className="row">
              <span>{t('profile.rangeConsentOff', { range: rangeName })}</span>
              <span className="spacer" />
              <button className="btn primary sm" onClick={() => toggleRangeConsent(true)}>{t('consent.accept')}</button>
            </div>
          )}
        </Card>
      )}

      <div className="grid-2">
        <Card title={t('profile.password')}>
          <div className="stack">
            {pwMsg && <Alert tone={pwMsg.ok ? 'ok' : 'bad'}>{pwMsg.text}</Alert>}
            <Field label={t('profile.currentPassword')}>
              <input type="password" autoComplete="current-password" value={pw.currentPassword} onChange={(ev) => setPw({ ...pw, currentPassword: ev.target.value })} />
            </Field>
            <Field label={t('profile.newPassword')} hint={t('auth.passwordHint')}>
              <input type="password" autoComplete="new-password" value={pw.newPassword} onChange={(ev) => setPw({ ...pw, newPassword: ev.target.value })} />
            </Field>
            <div><button className="btn" onClick={changePassword} disabled={!pw.currentPassword || pw.newPassword.length < 10}>{t('profile.password')}</button></div>
          </div>
        </Card>
        <Card title={t('profile.gdpr')}>
          <p className="muted">{t('profile.gdprText')}</p>
          <div className="row">
            <button id="profile-export-zip" className="btn" onClick={() => downloadFile('/api/me/export.zip', 'arsenal-export.zip')}>{t('profile.exportZip')}</button>
            <button id="profile-export-json" className="btn" onClick={() => downloadFile('/api/me/export', 'arsenal-export.json')}>{t('profile.export')}</button>
            <button id="profile-delete" className="btn danger" onClick={() => setDeleting(true)}>{t('profile.deleteAccount')}</button>
          </div>
        </Card>
      </div>
      <Card title={t('profile.import')}>
        <p className="muted">{t('profile.importText')}</p>
        {importMsg && <Alert id="profile-imported" tone="ok">{importMsg}</Alert>}
        <input id="profile-import-file" type="file" accept=".zip,application/zip" onChange={async (ev) => {
          const f = ev.target.files?.[0]
          if (!f) return
          const fd = new FormData()
          fd.append('file', f)
          try {
            const r = await api<{ weapons: number; licences: number; files: number; sessions: number }>('/api/me/import', { method: 'POST', body: fd })
            setImportMsg(t('profile.imported', { w: r.weapons, l: r.licences, f: r.files, s: r.sessions }))
            reload()
          } catch (err) {
            setError(err)
          }
        }} />
      </Card>
      <div>
      </div>
      {deleting && <DeleteAccount onClose={() => setDeleting(false)} onDeleted={() => { setUser(null); navigate('/login') }} />}
    </Page>
  )
}

function DeleteAccount({ onClose, onDeleted }: { onClose: () => void; onDeleted: () => void }) {
  const { t } = useI18n()
  const [password, setPassword] = useState('')
  const [error, setError] = useState<unknown>(null)
  const del = async () => {
    try {
      await api('/api/me', { method: 'DELETE', body: { password } })
      alert(t('profile.deleted'))
      onDeleted()
    } catch (err) {
      setError(err)
    }
  }
  return (
    <Modal title={t('profile.deleteAccount')} onClose={onClose} footer={
      <>
        <button className="btn" onClick={onClose}>{t('common.cancel')}</button>
        <button id="delete-confirm" className="btn danger" disabled={!password} onClick={del}>{t('profile.deleteAccount')}</button>
      </>
    }>
      <div className="stack">
        <Alert tone="warn">{t('profile.deleteConfirm')}</Alert>
        <ErrorText error={error} />
        <Field id="delete-password" label={t('auth.password')}>
          <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} autoFocus autoComplete="current-password" />
        </Field>
      </div>
    </Modal>
  )
}
