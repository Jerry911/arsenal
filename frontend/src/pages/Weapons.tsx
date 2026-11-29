import { useState } from 'react'
import { ACTION_TYPES, api, LEGAL_BASES, WEAPON_CATEGORIES, WEAPON_STATUSES, type Weapon } from '../api'
import { Badge, Card, Check, clean, Empty, ErrorText, Field, Modal, numOrNull, Page, useLoad } from '../components/ui'
import { useI18n } from '../i18n'

const EMPTY: Weapon = { category: 'PISTOL', make: '', status: 'OWNED', legalBasis: 'MODEL4' }

export default function Weapons() {
  const { t, e } = useI18n()
  const { data, reload } = useLoad(() => api<Weapon[]>('/api/weapons'))
  const [editing, setEditing] = useState<Weapon | null>(null)
  const [showDisposed, setShowDisposed] = useState(false)
  const list = (data ?? []).filter((w) => showDisposed || w.status !== 'DISPOSED')
  const tone = (s: Weapon['status']) => (s === 'OWNED' ? 'ok' : s === 'DISPOSED' ? 'neutral' : 'info')

  return (
    <Page title={t('weapon.title')} actions={<button className="btn primary" onClick={() => setEditing({ ...EMPTY })}>+ {t('weapon.add')}</button>}>
      <Card actions={<Check checked={showDisposed} onChange={setShowDisposed}>{t('weapon.showDisposed')}</Check>} title={' '}>
        {data && list.length === 0 && <Empty>{t('weapon.empty')}</Empty>}
        {list.length > 0 && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>{t('weapon.make')} / {t('weapon.model')}</th>
                  <th>{t('weapon.category')}</th>
                  <th>{t('weapon.calibre')}</th>
                  <th>{t('weapon.serial')}</th>
                  <th>{t('weapon.legalBasis')}</th>
                  <th>{t('weapon.status')}</th>
                </tr>
              </thead>
              <tbody>
                {list.map((w) => (
                  <tr key={w.id} className={'clickable' + (w.status === 'DISPOSED' ? ' dim' : '')} onClick={() => setEditing(w)}>
                    <td><div className="cell-title">{w.make} {w.model}</div></td>
                    <td>{e('cat', w.category)}<div className="cell-sub">{e('act', w.actionType)}</div></td>
                    <td>{w.calibre}</td>
                    <td className="mono">{w.serialNumber}</td>
                    <td>{e('lb', w.legalBasis)}</td>
                    <td><Badge tone={tone(w.status)}>{e('ws', w.status)}</Badge></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>
      {editing && <WeaponForm weapon={editing} onClose={() => setEditing(null)} onSaved={() => { setEditing(null); reload() }} />}
    </Page>
  )
}

function WeaponForm({ weapon, onClose, onSaved }: { weapon: Weapon; onClose: () => void; onSaved: () => void }) {
  const { t, e } = useI18n()
  const [w, setW] = useState<Weapon>(weapon)
  const [error, setError] = useState<unknown>(null)
  const set = <K extends keyof Weapon>(k: K, v: Weapon[K]) => setW({ ...w, [k]: v })
  const str = (k: keyof Weapon) => ({ value: (w[k] as string | null | undefined) ?? '', onChange: (ev: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => set(k, ev.target.value as never) })
  const num = (k: 'capacity' | 'barrelLengthMm' | 'totalLengthMm') => ({ type: 'number', min: 0, value: w[k] ?? '', onChange: (ev: React.ChangeEvent<HTMLInputElement>) => set(k, numOrNull(ev.target.value)) })

  const save = async () => {
    try {
      const body = clean(w)
      if (w.id) await api(`/api/weapons/${w.id}`, { method: 'PUT', body })
      else await api('/api/weapons', { method: 'POST', body })
      onSaved()
    } catch (err) {
      setError(err)
    }
  }
  const remove = async () => {
    if (!w.id || !confirm(t('common.confirmDelete'))) return
    await api(`/api/weapons/${w.id}`, { method: 'DELETE' })
    onSaved()
  }

  return (
    <Modal wide title={w.id ? t('weapon.edit') : t('weapon.add')} onClose={onClose} footer={
      <>
        {w.id && <button className="btn danger" onClick={remove}>{t('common.delete')}</button>}
        <span className="spacer" />
        <button className="btn" onClick={onClose}>{t('common.cancel')}</button>
        <button className="btn primary" onClick={save} disabled={!w.make.trim()}>{t('common.save')}</button>
      </>
    }>
      <ErrorText error={error} />
      <div className="form-grid">
        <Field label={t('weapon.category')}>
          <select value={w.category} onChange={(ev) => set('category', ev.target.value as Weapon['category'])}>
            {WEAPON_CATEGORIES.map((c) => <option key={c} value={c}>{e('cat', c)}</option>)}
          </select>
        </Field>
        <Field label={t('weapon.action')}>
          <select value={w.actionType ?? ''} onChange={(ev) => set('actionType', (ev.target.value || null) as Weapon['actionType'])}>
            <option value="">—</option>
            {ACTION_TYPES.map((c) => <option key={c} value={c}>{e('act', c)}</option>)}
          </select>
        </Field>
        <Field label={t('weapon.make')}><input {...str('make')} required /></Field>
        <Field label={t('weapon.model')}><input {...str('model')} /></Field>
        <Field label={t('weapon.calibre')}><input {...str('calibre')} placeholder="9x19mm" /></Field>
        <Field label={t('weapon.serial')}><input {...str('serialNumber')} className="mono" /></Field>
        <Field label={t('weapon.capacity')}><input {...num('capacity')} /></Field>
        <Field label={t('weapon.barrel')}><input {...num('barrelLengthMm')} /></Field>
        <Field label={t('weapon.total')}><input {...num('totalLengthMm')} /></Field>
        <Field label={t('weapon.status')}>
          <select value={w.status} onChange={(ev) => set('status', ev.target.value as Weapon['status'])}>
            {WEAPON_STATUSES.map((c) => <option key={c} value={c}>{e('ws', c)}</option>)}
          </select>
        </Field>
        <Field label={t('weapon.legalBasis')}>
          <select value={w.legalBasis ?? ''} onChange={(ev) => set('legalBasis', (ev.target.value || null) as Weapon['legalBasis'])}>
            <option value="">—</option>
            {LEGAL_BASES.map((c) => <option key={c} value={c}>{e('lb', c)}</option>)}
          </select>
        </Field>
        <Field label={t('weapon.acquiredOn')}><input type="date" {...str('acquiredOn')} /></Field>
        <Field label={t('weapon.acquiredFrom')}><input {...str('acquiredFrom')} /></Field>
        {w.status === 'DISPOSED' && (
          <>
            <Field label={t('weapon.disposedOn')}><input type="date" {...str('disposedOn')} /></Field>
            <Field label={t('weapon.disposedTo')}><input {...str('disposedTo')} /></Field>
          </>
        )}
        <Field label={t('weapon.notes')} wide><textarea {...str('notes')} /></Field>
      </div>
    </Modal>
  )
}
