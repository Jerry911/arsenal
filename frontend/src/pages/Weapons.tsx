import { useRef, useState } from 'react'
import { ACTION_TYPES, api, CLASSIFICATIONS, LEGAL_BASES, WEAPON_CATEGORIES, WEAPON_STATUSES, type Weapon } from '../api'
import { Files } from '../components/Files'
import { Alert, Badge, Card, Check, clean, Empty, ErrorText, Field, Modal, numOrNull, Page, useLoad } from '../components/ui'
import { useI18n } from '../i18n'

const EMPTY: Weapon = { category: 'PISTOL', make: '', status: 'OWNED', legalBasis: 'MODEL4' }

export default function Weapons() {
  const { t, e } = useI18n()
  const { data, reload } = useLoad(() => api<Weapon[]>('/api/weapons'))
  const [editing, setEditing] = useState<Weapon | null>(null)
  const [importing, setImporting] = useState(false)
  const [showDisposed, setShowDisposed] = useState(false)
  const list = (data ?? []).filter((w) => showDisposed || w.status !== 'DISPOSED')
  const tone = (s: Weapon['status']) => (s === 'OWNED' ? 'ok' : s === 'DISPOSED' ? 'neutral' : 'info')

  return (
    <Page title={t('weapon.title')} actions={
      <>
        <button id="weapon-import" className="btn" onClick={() => setImporting(true)}>{t('weapon.import')}</button>
        <button id="weapon-add" className="btn primary" onClick={() => setEditing({ ...EMPTY })}>+ {t('weapon.add')}</button>
      </>
    }>
      <Card actions={<Check checked={showDisposed} onChange={setShowDisposed}>{t('weapon.showDisposed')}</Check>} title={' '}>
        {data && list.length === 0 && <Empty>{t('weapon.empty')}</Empty>}
        {list.length > 0 && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th></th>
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
                  <tr key={w.id} id={'weapon-row-' + w.id} className={'clickable' + (w.status === 'DISPOSED' ? ' dim' : '')} onClick={() => setEditing(w)}>
                    <td style={{ width: 64 }}>{w.photoId ? <img className="thumb" src={`/api/attachments/${w.photoId}`} alt="" loading="lazy" /> : <span className="thumb empty">—</span>}</td>
                    <td><div className="cell-title">{w.make} {w.model}</div><div className="cell-sub">{e('cls', w.classification)}</div></td>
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
      {editing && <WeaponForm weapon={editing} onClose={() => { setEditing(null); reload() }} onSaved={(w) => { setEditing(w); reload() }} />}
      {importing && <ImportDialog onClose={() => { setImporting(false); reload() }} />}
    </Page>
  )
}

function WeaponForm({ weapon, onClose, onSaved }: { weapon: Weapon; onClose: () => void; onSaved: (w: Weapon) => void }) {
  const { t, e } = useI18n()
  const [w, setW] = useState<Weapon>(weapon)
  const [tab, setTab] = useState<'details' | 'files'>('details')
  const [error, setError] = useState<unknown>(null)
  const [saved, setSaved] = useState(false)
  const set = <K extends keyof Weapon>(k: K, v: Weapon[K]) => { setW({ ...w, [k]: v }); setSaved(false) }
  const str = (k: keyof Weapon) => ({ value: (w[k] as string | null | undefined) ?? '', onChange: (ev: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => set(k, ev.target.value as never) })
  const num = (k: 'capacity' | 'barrelLengthMm' | 'totalLengthMm' | 'purchasePrice' | 'salePrice') => ({ type: 'number', min: 0, step: k.endsWith('Price') ? '0.01' : '1', value: w[k] ?? '', onChange: (ev: React.ChangeEvent<HTMLInputElement>) => set(k, numOrNull(ev.target.value)) })

  const save = async () => {
    try {
      const body = clean({ ...w, photoId: undefined })
      const r = w.id ? await api<Weapon>(`/api/weapons/${w.id}`, { method: 'PUT', body }) : await api<Weapon>('/api/weapons', { method: 'POST', body })
      setW(r)
      setSaved(true)
      onSaved(r)
    } catch (err) {
      setError(err)
    }
  }
  const remove = async () => {
    if (!w.id || !confirm(t('common.confirmDelete'))) return
    await api(`/api/weapons/${w.id}`, { method: 'DELETE' })
    onClose()
  }

  return (
    <Modal id="weapon-dialog" wide title={w.id ? `${w.make} ${w.model ?? ''}` : t('weapon.add')} onClose={onClose} footer={
      <>
        {w.id && <button id="weapon-delete" className="btn danger" onClick={remove}>{t('common.delete')}</button>}
        <span className="spacer" />
        {saved && <Badge tone="ok">{t('common.saved')}</Badge>}
        <button id="weapon-close" className="btn" onClick={onClose}>{t('common.close')}</button>
        {tab === 'details' && <button id="weapon-save" className="btn primary" onClick={save} disabled={!w.make.trim()}>{t('common.save')}</button>}
      </>
    }>
      <div className="tabs">
        <button id="weapon-tab-details" className={tab === 'details' ? 'active' : ''} onClick={() => setTab('details')}>{t('weapon.details')}</button>
        <button id="weapon-tab-files" className={tab === 'files' ? 'active' : ''} onClick={() => setTab('files')}>{t('weapon.files')}</button>
      </div>
      {tab === 'files' ? (w.id ? <Files target="weapons" id={w.id} /> : <Alert tone="info">{t('weapon.saveFirst')}</Alert>) : (
        <>
          <ErrorText error={error} />
          <div className="form-grid">
            <Field id="weapon-category" label={t('weapon.category')}>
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
            <Field id="weapon-make" label={t('weapon.make')}><input {...str('make')} required /></Field>
            <Field id="weapon-model" label={t('weapon.model')}><input {...str('model')} /></Field>
            <Field id="weapon-calibre" label={t('weapon.calibre')}><input {...str('calibre')} placeholder="9x19mm" /></Field>
            <Field id="weapon-serial" label={t('weapon.serial')}><input {...str('serialNumber')} className="mono" /></Field>
            <Field label={t('weapon.capacity')}><input {...num('capacity')} /></Field>
            <Field label={t('weapon.barrel')}><input {...num('barrelLengthMm')} /></Field>
            <Field label={t('weapon.total')}><input {...num('totalLengthMm')} /></Field>
            <Field label={t('weapon.classification')}>
              <select value={w.classification ?? ''} onChange={(ev) => set('classification', (ev.target.value || null) as Weapon['classification'])}>
                <option value="">—</option>
                {CLASSIFICATIONS.map((c) => <option key={c} value={c}>{e('cls', c)}</option>)}
              </select>
            </Field>
            <Field id="weapon-status" label={t('weapon.status')}>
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
            <div className="field wide row">
              <Check checked={!!w.foldingStock} onChange={(v) => set('foldingStock', v)}>{t('weapon.foldingStock')}</Check>
              <Check checked={!!w.converted} onChange={(v) => set('converted', v)}>{t('weapon.converted')}</Check>
            </div>
            {w.converted && <Field label={t('weapon.conversionDetails')} wide><input {...str('conversionDetails')} /></Field>}
          </div>
          <h3 style={{ margin: '18px 0 10px' }}>{t('weapon.purchase')}</h3>
          <div className="form-grid">
            <Field label={t('weapon.acquiredOn')}><input type="date" {...str('acquiredOn')} /></Field>
            <Field label={t('weapon.acquiredFrom')}><input {...str('acquiredFrom')} /></Field>
            <Field label={t('weapon.purchasePrice')}><input {...num('purchasePrice')} /></Field>
            <Field label={t('weapon.purchaseDocument')}><input {...str('purchaseDocument')} /></Field>
          </div>
          {w.status === 'DISPOSED' && (
            <>
              <h3 style={{ margin: '18px 0 10px' }}>{t('weapon.sale')}</h3>
              <div className="form-grid">
                <Field label={t('weapon.disposedOn')}><input type="date" {...str('disposedOn')} /></Field>
                <Field label={t('weapon.disposedTo')}><input {...str('disposedTo')} /></Field>
                <Field label={t('weapon.salePrice')}><input {...num('salePrice')} /></Field>
                <Field label={t('weapon.saleDocument')}><input {...str('saleDocument')} /></Field>
              </div>
            </>
          )}
          <div className="form-grid" style={{ marginTop: 14 }}>
            <Field label={t('weapon.notes')} wide><textarea {...str('notes')} /></Field>
          </div>
        </>
      )}
    </Modal>
  )
}

interface Preview { headers: string[]; recognised: Record<string, string>; weapons: Weapon[]; warnings: string[] }

function ImportDialog({ onClose }: { onClose: () => void }) {
  const { t, e, date } = useI18n()
  const ref = useRef<HTMLInputElement>(null)
  const [preview, setPreview] = useState<Preview | null>(null)
  const [error, setError] = useState<unknown>(null)
  const [done, setDone] = useState<number | null>(null)

  const choose = async (f?: File) => {
    if (!f) return
    setError(null)
    const fd = new FormData()
    fd.append('file', f)
    try {
      setPreview(await api<Preview>('/api/weapons/import/preview', { method: 'POST', body: fd }))
    } catch (err) {
      setError(err)
    }
  }
  const go = async () => {
    if (!preview) return
    try {
      const r = await api<{ imported: number }>('/api/weapons/import', { method: 'POST', body: preview.weapons })
      setDone(r.imported)
      setPreview(null)
    } catch (err) {
      setError(err)
    }
  }

  return (
    <Modal id="import-dialog" wide title={t('import.title')} onClose={onClose} footer={
      <>
        <button className="btn" onClick={onClose}>{t('common.close')}</button>
        {preview && preview.weapons.length > 0 && <button id="import-confirm" className="btn primary" onClick={go}>{t('import.go', { n: preview.weapons.length })}</button>}
      </>
    }>
      <div className="stack">
        <p className="muted">{t('import.intro')}</p>
        <ErrorText error={error} />
        {done != null && <Alert id="import-done" tone="ok">{t('import.done', { n: done })}</Alert>}
        <div>
          <input id="import-file" ref={ref} type="file" hidden accept=".xlsx,.xls,.csv" onChange={(ev) => choose(ev.target.files?.[0])} />
          <button className="btn" onClick={() => ref.current?.click()}>{t('import.choose')}</button>
        </div>
        {preview && (
          <>
            <div className="small"><strong>{t('import.recognised')}:</strong> {Object.entries(preview.recognised).map(([h, f]) => `${h} → ${f}`).join(' · ')}</div>
            {preview.warnings.length > 0 && <Alert tone="warn">{preview.warnings.join(' · ')}</Alert>}
            <strong id="import-count">{t('import.rows', { n: preview.weapons.length })}</strong>
            <div className="table-wrap" style={{ maxHeight: 320, overflow: 'auto' }}>
              <table>
                <thead><tr><th>{t('weapon.make')}</th><th>{t('weapon.model')}</th><th>{t('weapon.category')}</th><th>{t('weapon.calibre')}</th><th>{t('weapon.serial')}</th><th>{t('weapon.acquiredOn')}</th></tr></thead>
                <tbody>
                  {preview.weapons.map((w, i) => (
                    <tr key={i}><td>{w.make}</td><td>{w.model}</td><td>{e('cat', w.category)} {e('act', w.actionType)}</td><td>{w.calibre}</td><td className="mono">{w.serialNumber}</td><td>{date(w.acquiredOn)}</td></tr>
                  ))}
                </tbody>
              </table>
            </div>
          </>
        )}
      </div>
    </Modal>
  )
}
