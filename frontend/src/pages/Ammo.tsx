import { useState } from 'react'
import { api, COMPONENT_TYPES, type Ammo, type Component, type Recipe, type Weapon } from '../api'
import { Alert, Badge, Card, clean, Empty, ErrorText, Field, Modal, numOrNull, Page, useLoad } from '../components/ui'
import { useI18n, type TKey } from '../i18n'

type Tab = 'ammo' | 'components' | 'recipes'

export default function AmmoPage() {
  const { t } = useI18n()
  const [tab, setTab] = useState<Tab>('ammo')
  return (
    <Page title={t('ammo.title')}>
      <div className="tabs">
        {(['ammo', 'components', 'recipes'] as Tab[]).map((k) => (
          <button key={k} id={'ammo-tab-' + k} className={tab === k ? 'active' : ''} onClick={() => setTab(k)}>{t(('ammo.tab.' + k) as TKey)}</button>
        ))}
      </div>
      {tab === 'ammo' && <AmmoList />}
      {tab === 'components' && <ComponentList />}
      {tab === 'recipes' && <RecipeList />}
    </Page>
  )
}

/** Generic text/number input bindings for a plain object. */
function binder<T extends object>(obj: T, setObj: (o: T) => void) {
  return {
    str: (k: keyof T) => ({ value: (obj[k] as string | null | undefined) ?? '', onChange: (ev: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => setObj({ ...obj, [k]: ev.target.value }) }),
    num: (k: keyof T, step = 'any') => ({ type: 'number', step, value: (obj[k] as number | null | undefined) ?? '', onChange: (ev: React.ChangeEvent<HTMLInputElement>) => setObj({ ...obj, [k]: numOrNull(ev.target.value) }) }),
  }
}

function AmmoList() {
  const { t, e, date } = useI18n()
  const { data, reload } = useLoad(() => api<Ammo[]>('/api/ammo'))
  const [editing, setEditing] = useState<Ammo | null>(null)
  const [consume, setConsume] = useState<Ammo | null>(null)
  const totals = new Map<string, number>()
  for (const a of data ?? []) totals.set(a.calibre, (totals.get(a.calibre) ?? 0) + a.quantity)

  return (
    <Card actions={<button id="ammo-add" className="btn primary" onClick={() => setEditing({ kind: 'FACTORY', calibre: '', quantity: 0 })}>+ {t('ammo.add')}</button>}
      title={[...totals].map(([c, n]) => `${c}: ${n}`).join(' · ') || ' '}>
      {data && data.length === 0 && <Empty>{t('ammo.empty')}</Empty>}
      {data && data.length > 0 && (
        <div className="table-wrap">
          <table>
            <thead><tr><th>{t('ammo.calibre')}</th><th>{t('ammo.product')}</th><th>{t('ammo.kind')}</th><th>{t('ammo.lot')}</th><th>{t('ammo.quantity')}</th><th></th></tr></thead>
            <tbody>
              {data.map((a) => (
                <tr key={a.id} className="clickable" onClick={() => setEditing(a)}>
                  <td className="cell-title">{a.calibre}</td>
                  <td>{[a.brand, a.product].filter(Boolean).join(' ')}<div className="cell-sub">{[a.bulletType, a.bulletWeightGr && `${a.bulletWeightGr} gr`, a.storageLocation].filter(Boolean).join(' · ')}</div></td>
                  <td><Badge tone={a.kind === 'RELOAD' ? 'info' : 'neutral'}>{e('ak', a.kind)}</Badge><div className="cell-sub">{date(a.loadedOn ?? a.purchasedOn)}</div></td>
                  <td className="mono">{a.lot}</td>
                  <td className="cell-title">{a.quantity}</td>
                  <td className="actions"><button className="btn sm" onClick={(ev) => { ev.stopPropagation(); setConsume(a) }}>{t('ammo.consume')}</button></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {editing && <AmmoForm item={editing} onClose={() => { setEditing(null); reload() }} />}
      {consume && <ConsumeDialog item={consume} onClose={() => { setConsume(null); reload() }} />}
    </Card>
  )
}

function AmmoForm({ item, onClose }: { item: Ammo; onClose: () => void }) {
  const { t, e } = useI18n()
  const [a, setA] = useState<Ammo>(item)
  const [error, setError] = useState<unknown>(null)
  const { str, num } = binder(a, setA)
  const save = async () => {
    try {
      if (a.id) await api(`/api/ammo/${a.id}`, { method: 'PUT', body: clean(a) })
      else await api('/api/ammo', { method: 'POST', body: clean(a) })
      onClose()
    } catch (err) {
      setError(err)
    }
  }
  const remove = async () => {
    if (a.id && confirm(t('common.confirmDelete'))) {
      await api(`/api/ammo/${a.id}`, { method: 'DELETE' })
      onClose()
    }
  }
  return (
    <Modal wide title={a.id ? t('ammo.edit') : t('ammo.add')} onClose={onClose} footer={
      <>{a.id && <button className="btn danger" onClick={remove}>{t('common.delete')}</button>}<span className="spacer" />
        <button className="btn" onClick={onClose}>{t('common.cancel')}</button>
        <button id="ammo-save" className="btn primary" onClick={save} disabled={!a.calibre.trim()}>{t('common.save')}</button></>
    }>
      <ErrorText error={error} />
      <div className="form-grid">
        <Field label={t('ammo.kind')}>
          <select value={a.kind} onChange={(ev) => setA({ ...a, kind: ev.target.value as Ammo['kind'] })}>
            {(['FACTORY', 'RELOAD'] as const).map((k) => <option key={k} value={k}>{e('ak', k)}</option>)}
          </select>
        </Field>
        <Field id="ammo-calibre" label={t('ammo.calibre')}><input {...str('calibre')} required /></Field>
        <Field id="ammo-brand" label={t('ammo.brand')}><input {...str('brand')} /></Field>
        <Field label={t('ammo.product')}><input {...str('product')} /></Field>
        <Field label={t('ammo.bulletType')}><input {...str('bulletType')} placeholder="FMJ, JHP, LRN…" /></Field>
        <Field label={t('ammo.bulletWeight')}><input {...num('bulletWeightGr')} /></Field>
        <Field id="ammo-quantity" label={t('ammo.quantity')}><input {...num('quantity', '1')} /></Field>
        <Field label={t('ammo.lot')}><input {...str('lot')} /></Field>
        <Field label={t('ammo.location')}><input {...str('storageLocation')} /></Field>
        {a.kind === 'FACTORY' ? (
          <>
            <Field label={t('ammo.purchasedOn')}><input type="date" {...str('purchasedOn')} /></Field>
            <Field label={t('ammo.price')}><input {...num('price')} /></Field>
          </>
        ) : (
          <>
            <Field label={t('ammo.loadedOn')}><input type="date" {...str('loadedOn')} /></Field>
            <Field label={t('ammo.powder')}><input {...str('powder')} /></Field>
            <Field label={t('ammo.charge')}><input {...num('chargeGr')} /></Field>
            <Field label={t('ammo.primer')}><input {...str('primer')} /></Field>
            <Field label={t('ammo.case')}><input {...str('caseInfo')} /></Field>
            <Field label={t('ammo.oal')}><input {...num('oalMm')} /></Field>
          </>
        )}
        <Field label={t('weapon.notes')} wide><textarea {...str('notes')} /></Field>
      </div>
    </Modal>
  )
}

function ConsumeDialog({ item, onClose }: { item: Ammo; onClose: () => void }) {
  const { t } = useI18n()
  const [rounds, setRounds] = useState('')
  const go = async () => {
    await api(`/api/ammo/${item.id}/consume`, { method: 'POST', body: { rounds: Number(rounds) } })
    onClose()
  }
  return (
    <Modal title={`${item.calibre} ${item.brand ?? ''} ${item.product ?? ''}`} onClose={onClose} footer={
      <><button className="btn" onClick={onClose}>{t('common.cancel')}</button><button className="btn primary" disabled={!(Number(rounds) > 0)} onClick={go}>{t('ammo.consume')}</button></>
    }>
      <Field label={t('ammo.consumeRounds')}><input type="number" min={1} value={rounds} onChange={(e) => setRounds(e.target.value)} autoFocus /></Field>
    </Modal>
  )
}

function ComponentList() {
  const { t, e } = useI18n()
  const { data, reload } = useLoad(() => api<Component[]>('/api/reloading/components'))
  const [editing, setEditing] = useState<Component | null>(null)
  return (
    <Card actions={<button className="btn primary" onClick={() => setEditing({ type: 'POWDER', name: '', quantity: 0, unit: 'g' })}>+ {t('comp.add')}</button>} title={' '}>
      {data && data.length === 0 && <Empty>{t('comp.empty')}</Empty>}
      {data && data.length > 0 && (
        <div className="table-wrap">
          <table>
            <thead><tr><th>{t('comp.type')}</th><th>{t('comp.name')}</th><th>{t('ammo.calibre')}</th><th>{t('ammo.lot')}</th><th>{t('ammo.quantity')}</th></tr></thead>
            <tbody>
              {data.map((c) => (
                <tr key={c.id} className="clickable" onClick={() => setEditing(c)}>
                  <td>{e('ct', c.type)}</td>
                  <td className="cell-title">{[c.brand, c.name].filter(Boolean).join(' ')}<div className="cell-sub">{c.storageLocation}</div></td>
                  <td>{c.calibre}</td>
                  <td className="mono">{c.lot}</td>
                  <td className="cell-title">{c.quantity} {c.unit}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {editing && <ComponentForm item={editing} onClose={() => { setEditing(null); reload() }} />}
    </Card>
  )
}

function ComponentForm({ item, onClose }: { item: Component; onClose: () => void }) {
  const { t, e } = useI18n()
  const [c, setC] = useState<Component>(item)
  const [error, setError] = useState<unknown>(null)
  const { str, num } = binder(c, setC)
  const save = async () => {
    try {
      if (c.id) await api(`/api/reloading/components/${c.id}`, { method: 'PUT', body: clean(c) })
      else await api('/api/reloading/components', { method: 'POST', body: clean(c) })
      onClose()
    } catch (err) {
      setError(err)
    }
  }
  const remove = async () => {
    if (c.id && confirm(t('common.confirmDelete'))) {
      await api(`/api/reloading/components/${c.id}`, { method: 'DELETE' })
      onClose()
    }
  }
  return (
    <Modal title={c.id ? t('comp.edit') : t('comp.add')} onClose={onClose} footer={
      <>{c.id && <button className="btn danger" onClick={remove}>{t('common.delete')}</button>}<span className="spacer" />
        <button className="btn" onClick={onClose}>{t('common.cancel')}</button>
        <button className="btn primary" onClick={save} disabled={!c.name.trim()}>{t('common.save')}</button></>
    }>
      <ErrorText error={error} />
      <div className="form-grid">
        <Field label={t('comp.type')}>
          <select value={c.type} onChange={(ev) => { const type = ev.target.value as Component['type']; setC({ ...c, type, unit: type === 'POWDER' ? 'g' : 'pcs' }) }}>
            {COMPONENT_TYPES.map((k) => <option key={k} value={k}>{e('ct', k)}</option>)}
          </select>
        </Field>
        <Field label={t('ammo.brand')}><input {...str('brand')} /></Field>
        <Field label={t('comp.name')}><input {...str('name')} required /></Field>
        <Field label={t('ammo.calibre')}><input {...str('calibre')} /></Field>
        <Field label={t('ammo.quantity')}><input {...num('quantity')} /></Field>
        <Field label={t('comp.unit')}>
          <select value={c.unit} onChange={(ev) => setC({ ...c, unit: ev.target.value })}>
            {['pcs', 'g', 'gr', 'kg', 'lb'].map((u) => <option key={u} value={u}>{u}</option>)}
          </select>
        </Field>
        <Field label={t('ammo.lot')}><input {...str('lot')} /></Field>
        <Field label={t('ammo.location')}><input {...str('storageLocation')} /></Field>
        <Field label={t('weapon.notes')} wide><textarea {...str('notes')} /></Field>
      </div>
    </Modal>
  )
}

function RecipeList() {
  const { t } = useI18n()
  const { data, reload } = useLoad(() => api<Recipe[]>('/api/reloading/recipes'))
  const weapons = useLoad(() => api<Weapon[]>('/api/weapons'))
  const [editing, setEditing] = useState<Recipe | null>(null)
  const [loading, setLoading] = useState<Recipe | null>(null)
  const [msg, setMsg] = useState<string | null>(null)
  return (
    <Card actions={<button className="btn primary" onClick={() => setEditing({ name: '', calibre: '' })}>+ {t('recipe.add')}</button>} title={' '}>
      <Alert tone="warn">{t('recipe.disclaimer')}</Alert>
      {msg && <div style={{ marginTop: 10 }}><Alert tone="ok">{msg}</Alert></div>}
      {data && data.length === 0 && <div style={{ marginTop: 12 }}><Empty>{t('recipe.empty')}</Empty></div>}
      {data && data.length > 0 && (
        <div className="table-wrap" style={{ marginTop: 12 }}>
          <table>
            <thead><tr><th>{t('recipe.name')}</th><th>{t('ammo.calibre')}</th><th>{t('recipe.bullet')}</th><th>{t('ammo.powder')}</th><th>{t('ammo.primer')}</th><th>{t('ammo.oal')}</th><th></th></tr></thead>
            <tbody>
              {data.map((r) => (
                <tr key={r.id} className="clickable" onClick={() => setEditing(r)}>
                  <td className="cell-title">{r.name}</td>
                  <td>{r.calibre}</td>
                  <td>{r.bullet}{r.bulletWeightGr ? ` ${r.bulletWeightGr} gr` : ''}</td>
                  <td>{r.powder}{r.chargeGr ? ` · ${r.chargeGr} gr` : ''}</td>
                  <td>{r.primer}</td>
                  <td>{r.oalMm}</td>
                  <td className="actions"><button className="btn sm" onClick={(ev) => { ev.stopPropagation(); setLoading(r) }}>{t('recipe.load')}</button></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {editing && <RecipeForm item={editing} weapons={weapons.data ?? []} onClose={() => { setEditing(null); reload() }} />}
      {loading && <BatchDialog recipe={loading} onClose={(n) => { setLoading(null); if (n) setMsg(t('recipe.loaded', { n })) }} />}
    </Card>
  )
}

function RecipeForm({ item, weapons, onClose }: { item: Recipe; weapons: Weapon[]; onClose: () => void }) {
  const { t } = useI18n()
  const [r, setR] = useState<Recipe>(item)
  const [error, setError] = useState<unknown>(null)
  const { str, num } = binder(r, setR)
  const save = async () => {
    try {
      if (r.id) await api(`/api/reloading/recipes/${r.id}`, { method: 'PUT', body: clean(r) })
      else await api('/api/reloading/recipes', { method: 'POST', body: clean(r) })
      onClose()
    } catch (err) {
      setError(err)
    }
  }
  const remove = async () => {
    if (r.id && confirm(t('common.confirmDelete'))) {
      await api(`/api/reloading/recipes/${r.id}`, { method: 'DELETE' })
      onClose()
    }
  }
  return (
    <Modal wide title={r.id ? t('recipe.edit') : t('recipe.add')} onClose={onClose} footer={
      <>{r.id && <button className="btn danger" onClick={remove}>{t('common.delete')}</button>}<span className="spacer" />
        <button className="btn" onClick={onClose}>{t('common.cancel')}</button>
        <button className="btn primary" onClick={save} disabled={!r.name.trim() || !r.calibre.trim()}>{t('common.save')}</button></>
    }>
      <ErrorText error={error} />
      <div className="form-grid">
        <Field label={t('recipe.name')}><input {...str('name')} required /></Field>
        <Field label={t('ammo.calibre')}><input {...str('calibre')} required /></Field>
        <Field label={t('recipe.bullet')}><input {...str('bullet')} /></Field>
        <Field label={t('ammo.bulletWeight')}><input {...num('bulletWeightGr')} /></Field>
        <Field label={t('ammo.powder')}><input {...str('powder')} /></Field>
        <Field label={t('ammo.charge')}><input {...num('chargeGr')} /></Field>
        <Field label={t('ammo.primer')}><input {...str('primer')} /></Field>
        <Field label={t('ammo.case')}><input {...str('caseInfo')} /></Field>
        <Field label={t('ammo.oal')}><input {...num('oalMm')} /></Field>
        <Field label={t('ammo.velocity')}><input {...num('velocityMs')} /></Field>
        <Field label={t('recipe.weapon')}>
          <select value={r.weaponId ?? ''} onChange={(ev) => setR({ ...r, weaponId: ev.target.value ? Number(ev.target.value) : null })}>
            <option value="">—</option>
            {weapons.map((w) => <option key={w.id} value={w.id}>{w.make} {w.model} {w.calibre ? `(${w.calibre})` : ''}</option>)}
          </select>
        </Field>
        <Field label={t('weapon.notes')} wide><textarea {...str('notes')} /></Field>
      </div>
    </Modal>
  )
}

function BatchDialog({ recipe, onClose }: { recipe: Recipe; onClose: (loaded?: number) => void }) {
  const { t } = useI18n()
  const { data } = useLoad(() => api<Component[]>('/api/reloading/components'))
  const [b, setB] = useState({ quantity: 50, powderId: '', primerId: '', bulletId: '', lot: '', loadedOn: new Date().toISOString().slice(0, 10), storageLocation: '' })
  const [error, setError] = useState<unknown>(null)
  const pick = (type: Component['type'], key: 'powderId' | 'primerId' | 'bulletId') => (
    <select value={b[key]} onChange={(ev) => setB({ ...b, [key]: ev.target.value })}>
      <option value="">—</option>
      {(data ?? []).filter((c) => c.type === type).map((c) => <option key={c.id} value={c.id}>{[c.brand, c.name, c.calibre].filter(Boolean).join(' ')} ({c.quantity} {c.unit})</option>)}
    </select>
  )
  const go = async () => {
    try {
      await api('/api/reloading/batches', {
        method: 'POST', body: {
          recipeId: recipe.id, quantity: b.quantity, lot: b.lot || null, loadedOn: b.loadedOn || null, storageLocation: b.storageLocation || null,
          powderId: b.powderId ? Number(b.powderId) : null, primerId: b.primerId ? Number(b.primerId) : null, bulletId: b.bulletId ? Number(b.bulletId) : null,
        },
      })
      onClose(b.quantity)
    } catch (err) {
      setError(err)
    }
  }
  return (
    <Modal title={t('recipe.loadTitle', { name: recipe.name })} onClose={() => onClose()} footer={
      <><button className="btn" onClick={() => onClose()}>{t('common.cancel')}</button><button className="btn primary" disabled={!(b.quantity > 0)} onClick={go}>{t('recipe.load')}</button></>
    }>
      <ErrorText error={error} />
      <p className="muted small">{t('recipe.loadHint')}</p>
      <div className="form-grid">
        <Field label={t('ammo.quantity')}><input type="number" min={1} value={b.quantity} onChange={(ev) => setB({ ...b, quantity: Number(ev.target.value) })} /></Field>
        <Field label={t('ammo.loadedOn')}><input type="date" value={b.loadedOn} onChange={(ev) => setB({ ...b, loadedOn: ev.target.value })} /></Field>
        <Field label={t('ammo.powder')}>{pick('POWDER', 'powderId')}</Field>
        <Field label={t('ammo.primer')}>{pick('PRIMER', 'primerId')}</Field>
        <Field label={t('recipe.bullet')}>{pick('BULLET', 'bulletId')}</Field>
        <Field label={t('ammo.lot')}><input value={b.lot} onChange={(ev) => setB({ ...b, lot: ev.target.value })} /></Field>
        <Field label={t('ammo.location')}><input value={b.storageLocation} onChange={(ev) => setB({ ...b, storageLocation: ev.target.value })} /></Field>
      </div>
    </Modal>
  )
}
