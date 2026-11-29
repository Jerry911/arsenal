import { useState } from 'react'
import { api, SSL_CATEGORIES, type Ammo, type LogSummary, type Session, type Weapon } from '../api'
import { Alert, Badge, Card, clean, Empty, ErrorText, Field, Modal, numOrNull, Page, useLoad } from '../components/ui'
import { useI18n } from '../i18n'

export default function LogPage() {
  const { t, date } = useI18n()
  const summary = useLoad(() => api<LogSummary>('/api/log/summary'))
  const { data, reload } = useLoad(() => api<Session[]>('/api/log'))
  const weapons = useLoad(() => api<Weapon[]>('/api/weapons'))
  const ammo = useLoad(() => api<Ammo[]>('/api/ammo'))
  const [editing, setEditing] = useState<Session | null>(null)
  const s = summary.data
  const refresh = () => { reload(); summary.reload(); ammo.reload() }
  const weaponName = (id?: number | null) => { const w = weapons.data?.find((x) => x.id === id); return w ? `${w.make} ${w.model ?? ''}` : '' }

  return (
    <Page title={t('log.title')} intro={t('log.intro')}
      actions={<button id="log-add" className="btn primary" onClick={() => setEditing({ sessionDate: new Date().toISOString().slice(0, 10) })}>+ {t('log.add')}</button>}>
      {s && (
        <Card title={s.anniversaryKnown ? t('log.period', { from: date(s.periodStart), to: date(s.periodEnd) }) : t('log.periodCalendar', { from: date(s.periodStart), to: date(s.periodEnd) })}
          actions={s.licenceNumber ? <Badge tone="neutral">{s.licenceNumber}{s.categories ? ` · ${s.categories}` : ''}</Badge> : undefined}>
          <div className="grid-2">
            <div>
              <div className="row"><strong>{t('log.sessions')}</strong><span className="spacer" /><strong id="log-valid">{s.validSessions} / {s.requiredSessions}</strong></div>
              <div className={'progress' + (s.validSessions >= s.requiredSessions ? ' done' : '')} style={{ marginTop: 6 }}>
                <div style={{ width: `${Math.min(100, (s.validSessions / s.requiredSessions) * 100)}%` }} />
              </div>
              <div className="cell-sub" style={{ marginTop: 6 }}>{Object.entries(s.perCategory).map(([c, n]) => `${c}: ${n}`).join(' · ')}</div>
            </div>
            <div>
              <div className="row"><strong>{t('log.quarters')}</strong><span className="spacer" /><strong id="log-quarters">{s.quarters} / {s.requiredQuarters}</strong></div>
              <div className={'progress' + (s.quarters >= s.requiredQuarters ? ' done' : '')} style={{ marginTop: 6 }}>
                <div style={{ width: `${Math.min(100, (s.quarters / s.requiredQuarters) * 100)}%` }} />
              </div>
            </div>
          </div>
          <div className="stack" style={{ marginTop: 14 }}>
            {s.ok ? <Alert id="log-ok" tone="ok">{t('log.ok')}</Alert> : (
              <Alert id="log-not-ok" tone="warn">
                {s.validSessions < s.requiredSessions && t('log.notYet', { n: s.requiredSessions - s.validSessions })}{' '}
                {s.quarters < s.requiredQuarters && t('log.needQuarter')}
              </Alert>
            )}
            {s.unsigned > 0 && <Alert tone="info">{t('log.unsigned', { n: s.unsigned })}</Alert>}
            {s.renewalFrom && <div className="muted small">{t('log.renewal', { from: date(s.renewalFrom), to: date(s.renewalUntil) })}</div>}
          </div>
        </Card>
      )}
      <Card>
        {data && data.length === 0 && <Empty>{t('log.empty')}</Empty>}
        {data && data.length > 0 && (
          <div className="table-wrap">
            <table>
              <thead><tr><th>{t('log.date')}</th><th>{t('log.category')}</th><th>{t('log.club')}</th><th>{t('log.weapon')}</th><th>{t('log.rounds')}</th><th>{t('log.signedBy')}</th></tr></thead>
              <tbody>
                {data.map((x) => (
                  <tr key={x.id} className="clickable" onClick={() => setEditing(x)}>
                    <td className="cell-title">{date(x.sessionDate)}</td>
                    <td>{x.category ? <span className="lane-tag">{x.category}</span> : '—'}</td>
                    <td>{x.club}{x.checkInId && <div className="cell-sub">{t('log.fromRange')}</div>}</td>
                    <td>{weaponName(x.weaponId)}</td>
                    <td>{x.rounds}</td>
                    <td>{x.signedBy || <Badge tone="warn">{t('log.unsignedBadge')}</Badge>}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <p className="muted small" style={{ marginTop: 14 }}>{t('log.disclaimer')}</p>
      </Card>
      {editing && <SessionForm item={editing} weapons={weapons.data ?? []} ammo={ammo.data ?? []} onClose={() => { setEditing(null); refresh() }} />}
    </Page>
  )
}

function SessionForm({ item, weapons, ammo, onClose }: { item: Session; weapons: Weapon[]; ammo: Ammo[]; onClose: () => void }) {
  const { t } = useI18n()
  const [s, setS] = useState<Session>(item)
  const [error, setError] = useState<unknown>(null)
  const fromRange = !!item.checkInId
  const save = async () => {
    try {
      if (s.id) await api(`/api/log/${s.id}`, { method: 'PUT', body: clean(s) })
      else await api('/api/log', { method: 'POST', body: clean(s) })
      onClose()
    } catch (err) {
      setError(err)
    }
  }
  const remove = async () => {
    if (s.id && confirm(t('common.confirmDelete'))) {
      await api(`/api/log/${s.id}`, { method: 'DELETE' })
      onClose()
    }
  }
  return (
    <Modal title={s.id ? t('log.edit') : t('log.add')} onClose={onClose} footer={
      <>{s.id && <button className="btn danger" onClick={remove}>{t('common.delete')}</button>}<span className="spacer" />
        <button className="btn" onClick={onClose}>{t('common.cancel')}</button>
        <button id="log-save" className="btn primary" onClick={save}>{t('common.save')}</button></>
    }>
      <ErrorText error={error} />
      <div className="form-grid">
        <Field id="log-date" label={t('log.date')}><input type="date" value={s.sessionDate} onChange={(e) => setS({ ...s, sessionDate: e.target.value })} /></Field>
        <Field id="log-category" label={t('log.category')} hint={t('licence.categoriesHint')}>
          <select value={s.category ?? ''} onChange={(e) => setS({ ...s, category: e.target.value || null })}>
            <option value="">—</option>
            {SSL_CATEGORIES.map((c) => <option key={c} value={c}>{c}</option>)}
          </select>
        </Field>
        <Field id="log-club" label={t('log.club')}><input value={s.club ?? ''} onChange={(e) => setS({ ...s, club: e.target.value })} /></Field>
        <Field label={t('log.weapon')}>
          <select value={s.weaponId ?? ''} onChange={(e) => setS({ ...s, weaponId: e.target.value ? Number(e.target.value) : null })}>
            <option value="">—</option>
            {weapons.filter((w) => w.status !== 'DISPOSED').map((w) => <option key={w.id} value={w.id}>{w.make} {w.model}</option>)}
          </select>
        </Field>
        {!s.id && (
          <Field label={t('log.ammo')}>
            <select value={s.ammoId ?? ''} onChange={(e) => setS({ ...s, ammoId: e.target.value ? Number(e.target.value) : null })}>
              <option value="">—</option>
              {ammo.filter((a) => a.quantity > 0).map((a) => <option key={a.id} value={a.id}>{a.calibre} {a.brand} {a.product} ({a.quantity})</option>)}
            </select>
          </Field>
        )}
        <Field label={t('log.rounds')}><input type="number" min={0} value={s.rounds ?? ''} onChange={(e) => setS({ ...s, rounds: numOrNull(e.target.value) })} /></Field>
        <Field id="log-signed-by" label={t('log.signedBy')} hint={t('log.signedHint')}>
          <input value={s.signedBy ?? ''} disabled={fromRange && !!item.signedBy} onChange={(e) => setS({ ...s, signedBy: e.target.value })} />
        </Field>
        <Field label={t('weapon.notes')} wide><textarea value={s.notes ?? ''} onChange={(e) => setS({ ...s, notes: e.target.value })} /></Field>
      </div>
    </Modal>
  )
}
