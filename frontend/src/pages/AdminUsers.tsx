import { useState } from 'react'
import { api, type Role } from '../api'
import { useAuth } from '../auth'
import { Alert, Badge, Card, ErrorText, Field, Modal, Page, useLoad } from '../components/ui'
import { useI18n, type TKey } from '../i18n'

interface AdminUser { id: number; email: string; firstName: string; lastName: string; role: Role; enabled: boolean; createdAt: string; lastLoginAt?: string }

export default function AdminUsers() {
  const { t, dateTime } = useI18n()
  const { user: me } = useAuth()
  const { data, reload } = useLoad(() => api<AdminUser[]>('/api/admin/users'))
  const [error, setError] = useState<unknown>(null)
  const [notice, setNotice] = useState<string | null>(null)
  const [creating, setCreating] = useState(false)
  const [q, setQ] = useState('')

  const patch = async (u: AdminUser, body: Partial<AdminUser>) => {
    setError(null)
    try {
      await api(`/api/admin/users/${u.id}`, { method: 'PATCH', body })
      reload()
    } catch (err) {
      setError(err)
    }
  }
  const reset = async (u: AdminUser) => {
    const r = await api<{ temporaryPassword: string }>(`/api/admin/users/${u.id}/reset-password`, { method: 'POST' })
    setNotice(`${u.email}: ` + t('admin.tempPassword', { pw: r.temporaryPassword }))
  }
  const remove = async (u: AdminUser) => {
    if (!confirm(t('common.confirmDelete') + `\n${u.email}`)) return
    setError(null)
    try {
      await api(`/api/admin/users/${u.id}`, { method: 'DELETE' })
      reload()
    } catch (err) {
      setError(err)
    }
  }
  const list = (data ?? []).filter((u) => (u.firstName + ' ' + u.lastName + ' ' + u.email).toLowerCase().includes(q.toLowerCase()))

  return (
    <Page title={t('admin.users')} intro={t('admin.usersInfo')} actions={<button className="btn primary" onClick={() => setCreating(true)}>+ {t('admin.newUser')}</button>}>
      <ErrorText error={error} />
      {notice && <Alert tone="ok"><span className="mono">{notice}</span></Alert>}
      <Card actions={<input placeholder={t('common.search')} value={q} onChange={(e) => setQ(e.target.value)} style={{ maxWidth: 260 }} />} title={`${data?.length ?? ''}`}>
        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>{t('auth.lastName')}</th><th>{t('admin.role')}</th><th>{t('admin.lastLogin')}</th><th></th></tr>
            </thead>
            <tbody>
              {list.map((u) => (
                <tr key={u.id} className={u.enabled ? '' : 'dim'}>
                  <td><div className="cell-title">{u.lastName} {u.firstName}</div><div className="cell-sub">{u.email}</div></td>
                  <td>
                    <select value={u.role} onChange={(e) => patch(u, { role: e.target.value as Role })} disabled={u.id === me?.id} style={{ maxWidth: 210 }}>
                      {(['USER', 'STAFF', 'ADMIN'] as Role[]).map((r) => <option key={r} value={r}>{t(('admin.role.' + r) as TKey)}</option>)}
                    </select>
                  </td>
                  <td className="muted small">{dateTime(u.lastLoginAt)}{!u.enabled && <> <Badge tone="bad">{t('admin.disabled')}</Badge></>}</td>
                  <td className="actions">
                    {u.id !== me?.id && (
                      <>
                        <button className="btn sm ghost" onClick={() => patch(u, { enabled: !u.enabled })}>{u.enabled ? t('admin.block') : t('admin.unblock')}</button>
                        <button className="btn sm ghost" onClick={() => reset(u)}>{t('admin.resetPassword')}</button>
                        <button className="btn sm ghost" onClick={() => remove(u)}>{t('common.delete')}</button>
                      </>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </Card>
      {creating && <NewUser onClose={() => setCreating(false)} onCreated={(msg) => { setCreating(false); setNotice(msg); reload() }} />}
    </Page>
  )
}

function NewUser({ onClose, onCreated }: { onClose: () => void; onCreated: (msg: string) => void }) {
  const { t, lang } = useI18n()
  const [f, setF] = useState({ email: '', firstName: '', lastName: '', role: 'USER' as Role, language: lang })
  const [error, setError] = useState<unknown>(null)
  const create = async () => {
    try {
      const r = await api<{ temporaryPassword: string }>('/api/admin/users', { method: 'POST', body: f })
      onCreated(`${f.email}: ` + t('admin.tempPassword', { pw: r.temporaryPassword }))
    } catch (err) {
      setError(err)
    }
  }
  return (
    <Modal title={t('admin.newUser')} onClose={onClose} footer={
      <>
        <button className="btn" onClick={onClose}>{t('common.cancel')}</button>
        <button className="btn primary" onClick={create} disabled={!f.email || !f.firstName || !f.lastName}>{t('common.add')}</button>
      </>
    }>
      <ErrorText error={error} />
      <div className="form-grid">
        <Field label={t('auth.firstName')}><input value={f.firstName} onChange={(e) => setF({ ...f, firstName: e.target.value })} /></Field>
        <Field label={t('auth.lastName')}><input value={f.lastName} onChange={(e) => setF({ ...f, lastName: e.target.value })} /></Field>
        <Field label={t('auth.email')} wide><input type="email" value={f.email} onChange={(e) => setF({ ...f, email: e.target.value })} /></Field>
        <Field label={t('admin.role')}>
          <select value={f.role} onChange={(e) => setF({ ...f, role: e.target.value as Role })}>
            {(['USER', 'STAFF', 'ADMIN'] as Role[]).map((r) => <option key={r} value={r}>{t(('admin.role.' + r) as TKey)}</option>)}
          </select>
        </Field>
        <Field label={t('profile.language')}>
          <select value={f.language} onChange={(e) => setF({ ...f, language: e.target.value as typeof lang })}>
            <option value="nl">Nederlands</option><option value="fr">Français</option><option value="en">English</option>
          </select>
        </Field>
      </div>
    </Modal>
  )
}
