import { useState } from 'react'
import { api, LICENCE_TYPES, SSL_CATEGORIES, type Licence, type Weapon } from '../api'
import { Files } from '../components/Files'
import { Check, clean, Empty, ErrorText, Field, Modal, Page, Card, useLoad } from '../components/ui'
import { useI18n } from '../i18n'
import { daysText, LicenceState } from './Dashboard'

export default function Licences() {
  const { t, e, date } = useI18n()
  const { data, reload } = useLoad(() => api<Licence[]>('/api/licences'))
  const { data: weapons } = useLoad(() => api<Weapon[]>('/api/weapons'))
  const [editing, setEditing] = useState<Licence | null>(null)
  const weaponName = (id?: number | null) => {
    const w = weapons?.find((x) => x.id === id)
    return w ? `${w.make} ${w.model ?? ''}` : ''
  }

  return (
    <Page title={t('licence.title')} intro={t('licence.reminderInfo')}
      actions={<button id="licence-add" className="btn primary" onClick={() => setEditing({ type: 'SPORT_SHOOTER_LICENCE' })}>+ {t('licence.add')}</button>}>
      <Card>
        {data && data.length === 0 && <Empty>{t('licence.empty')}</Empty>}
        {data && data.length > 0 && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>{t('licence.type')}</th>
                  <th>{t('licence.number')}</th>
                  <th>{t('licence.weapon')}</th>
                  <th>{t('licence.expiresOn')}</th>
                  <th></th>
                </tr>
              </thead>
              <tbody>
                {data.map((l) => (
                  <tr key={l.id} className="clickable" onClick={() => setEditing(l)}>
                    <td><div className="cell-title">{e('lt', l.type)}{l.categories ? ` · ${l.categories}` : ''}</div><div className="cell-sub">{l.issuingAuthority}</div></td>
                    <td className="mono">{l.number}</td>
                    <td>{weaponName(l.weaponId)}</td>
                    <td>{date(l.expiresOn)}<div className="cell-sub">{daysText(t, l)}</div></td>
                    <td className="actions"><LicenceState l={l} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>
      {editing && (
        <LicenceForm licence={editing} weapons={weapons ?? []} onClose={() => setEditing(null)} onSaved={() => { setEditing(null); reload() }} />
      )}
    </Page>
  )
}

function LicenceForm({ licence, weapons, onClose, onSaved }: { licence: Licence; weapons: Weapon[]; onClose: () => void; onSaved: () => void }) {
  const { t, e } = useI18n()
  const [l, setL] = useState<Licence>(licence)
  const [error, setError] = useState<unknown>(null)
  const str = (k: keyof Licence) => ({ value: (l[k] as string | null | undefined) ?? '', onChange: (ev: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => setL({ ...l, [k]: ev.target.value }) })

  const save = async () => {
    try {
      const body = clean({ ...l, state: undefined, daysLeft: undefined })
      if (l.id) await api(`/api/licences/${l.id}`, { method: 'PUT', body })
      else await api('/api/licences', { method: 'POST', body })
      onSaved()
    } catch (err) {
      setError(err)
    }
  }
  const remove = async () => {
    if (!l.id || !confirm(t('common.confirmDelete'))) return
    await api(`/api/licences/${l.id}`, { method: 'DELETE' })
    onSaved()
  }

  return (
    <Modal wide title={l.id ? t('licence.edit') : t('licence.add')} onClose={onClose} footer={
      <>
        {l.id && <button className="btn danger" onClick={remove}>{t('common.delete')}</button>}
        <span className="spacer" />
        <button className="btn" onClick={onClose}>{t('common.cancel')}</button>
        <button id="licence-save" className="btn primary" onClick={save}>{t('common.save')}</button>
      </>
    }>
      <ErrorText error={error} />
      <div className="form-grid">
        <Field id="licence-type" label={t('licence.type')} wide>
          <select value={l.type} onChange={(ev) => setL({ ...l, type: ev.target.value as Licence['type'] })}>
            {LICENCE_TYPES.map((c) => <option key={c} value={c}>{e('lt', c)}</option>)}
          </select>
        </Field>
        <Field id="licence-number" label={t('licence.number')}><input {...str('number')} /></Field>
        <Field label={t('licence.authority')}><input {...str('issuingAuthority')} /></Field>
        <Field id="licence-issued" label={t('licence.issuedOn')}><input type="date" {...str('issuedOn')} /></Field>
        <Field id="licence-expires" label={t('licence.expiresOn')}><input type="date" {...str('expiresOn')} /></Field>
        {(l.type === 'MODEL4' || l.type === 'MODEL9') && (
          <Field label={t('licence.weapon')} wide>
            <select value={l.weaponId ?? ''} onChange={(ev) => setL({ ...l, weaponId: ev.target.value ? Number(ev.target.value) : null })}>
              <option value="">{t('licence.noWeapon')}</option>
              {weapons.map((w) => <option key={w.id} value={w.id}>{w.make} {w.model} {w.serialNumber ? `(${w.serialNumber})` : ''}</option>)}
            </select>
          </Field>
        )}
        {(l.type === 'SPORT_SHOOTER_LICENCE' || l.type === 'PROVISIONAL_SPORT_SHOOTER_LICENCE') && (
          <div className="field wide">
            <span className="label">{t('licence.categories')}</span>
            <div className="row">
              {SSL_CATEGORIES.map((c) => {
                const set = new Set((l.categories ?? '').split(',').filter(Boolean))
                return (
                  <Check key={c} id={'licence-cat-' + c} checked={set.has(c)} onChange={(v) => { v ? set.add(c) : set.delete(c); setL({ ...l, categories: [...set].sort().join(',') }) }}>{c}</Check>
                )
              })}
            </div>
            <span className="hint">{t('licence.categoriesHint')}</span>
          </div>
        )}
        <Field label={t('weapon.notes')} wide><textarea {...str('notes')} /></Field>
      </div>
      {l.id && <div style={{ marginTop: 18 }}><Files target="licences" id={l.id} photos={false} /></div>}
    </Modal>
  )
}
