import { useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import { api, LISTING_CATEGORIES, type AttachmentMeta, type Listing, type Weapon, type Wish } from '../api'
import { useAuth } from '../auth'
import { Alert, Badge, Card, Check, clean, Empty, ErrorText, Field, Modal, numOrNull, Page, useLoad } from '../components/ui'
import { useI18n, type TKey } from '../i18n'

type Tab = 'all' | 'mine' | 'wishes'

const money = (n?: number | null) => (n == null ? null : new Intl.NumberFormat('nl-BE', { style: 'currency', currency: 'EUR' }).format(n))

export default function Board() {
  const { t } = useI18n()
  const { info } = useAuth()
  const [tab, setTab] = useState<Tab>('all')
  const all = useLoad(() => api<Listing[]>('/api/board/listings'))
  const mine = useLoad(() => api<Listing[]>('/api/board/mine'))
  const wishes = useLoad(() => api<Wish[]>('/api/board/wishes'))
  const [editing, setEditing] = useState<Listing | null>(null)
  const [viewing, setViewing] = useState<Listing | null>(null)

  if (info && !info.noticeboardEnabled) return <Page title={t('board.title')}><Alert tone="info">{t('board.off')}</Alert></Page>
  const reload = () => { all.reload(); mine.reload(); wishes.reload() }
  const newMatches = (wishes.data ?? []).reduce((n, w) => n + (w.newMatches ?? 0), 0)

  return (
    <Page title={t('board.title')} intro={t('board.intro')}
      actions={<button id="board-add" className="btn primary" onClick={() => setEditing({ category: 'PART_FREE', title: '' })}>+ {t('board.add')}</button>}>
      <div className="tabs">
        {(['all', 'mine', 'wishes'] as Tab[]).map((k) => (
          <button key={k} id={'board-tab-' + k} className={tab === k ? 'active' : ''} onClick={() => {
            setTab(k)
            if (k === 'wishes' && newMatches > 0) api('/api/board/wishes/seen', { method: 'POST' })
          }}>
            {t(('board.tab.' + k) as TKey)}{k === 'wishes' && newMatches > 0 && <span className="nav-badge">{newMatches}</span>}
          </button>
        ))}
      </div>
      {tab === 'all' && <Grid list={all.data} onOpen={setViewing} />}
      {tab === 'mine' && <Grid list={mine.data} onOpen={setEditing} />}
      {tab === 'wishes' && <Wishes list={wishes.data} reload={wishes.reload} onOpen={setViewing} />}
      {editing && <ListingForm listing={editing} onClose={() => { setEditing(null); reload() }} />}
      {viewing && <ListingView listing={viewing} onClose={() => setViewing(null)} />}
    </Page>
  )
}

function Grid({ list, onOpen }: { list: Listing[] | null; onOpen: (l: Listing) => void }) {
  const { t, e } = useI18n()
  if (!list) return null
  if (list.length === 0) return <Empty>{t('board.empty')}</Empty>
  return (
    <div className="listing-grid">
      {list.map((l) => (
        <div key={l.id} id={'listing-' + l.id} className="listing" onClick={() => onOpen(l)}>
          <div className="img" style={l.photoId ? { backgroundImage: `url(/api/attachments/${l.photoId})` } : undefined}>{!l.photoId && '◎'}</div>
          <div className="body">
            <div className="row" style={{ gap: 6 }}>
              <Badge tone="neutral">{e('lc', l.category)}</Badge>
              {l.status !== 'ACTIVE' && <Badge tone="warn">{t(('board.status.' + l.status) as TKey)}</Badge>}
            </div>
            <div className="cell-title">{l.title}</div>
            <div className="price">{money(l.price) ?? t('board.free')}</div>
            <div className="cell-sub">{[l.calibre, l.location, t('board.by', { name: l.seller ?? '' })].filter(Boolean).join(' · ')}</div>
          </div>
        </div>
      ))}
    </div>
  )
}

function ListingView({ listing, onClose }: { listing: Listing; onClose: () => void }) {
  const { t, e, date } = useI18n()
  const navigate = useNavigate()
  const photos = useLoad(() => api<AttachmentMeta[]>(`/api/listings/${listing.id}/attachments`))
  const [body, setBody] = useState('')
  const [error, setError] = useState<unknown>(null)
  const send = async () => {
    try {
      await api('/api/messages', { method: 'POST', body: { listingId: listing.id, body } })
      navigate(`/messages?with=${listing.sellerId}`)
    } catch (err) {
      setError(err)
    }
  }
  return (
    <Modal wide title={listing.title} onClose={onClose}>
      <div className="stack">
        {(photos.data ?? []).length > 0 && (
          <div className="photo-grid">
            {photos.data!.map((p) => <figure key={p.id}><a href={`/api/attachments/${p.id}`} target="_blank" rel="noopener"><img src={`/api/attachments/${p.id}`} alt="" /></a></figure>)}
          </div>
        )}
        <div className="row">
          <Badge tone="neutral">{e('lc', listing.category)}</Badge>
          <strong className="price">{money(listing.price) ?? t('board.free')}</strong>
          <span className="spacer" />
          <span className="muted small">{t('board.by', { name: listing.seller ?? '' })} · {date(listing.createdAt)}</span>
        </div>
        <dl className="summary-list">
          {listing.calibre && <><dt>{t('weapon.calibre')}</dt><dd>{listing.calibre}</dd></>}
          {listing.location && <><dt>{t('board.location')}</dt><dd>{listing.location}</dd></>}
        </dl>
        {listing.description && <p style={{ whiteSpace: 'pre-wrap' }}>{listing.description}</p>}
        {listing.permitRequired && <Alert tone="warn">{t('board.permitNote')}</Alert>}
        {!listing.mine && (
          <>
            <ErrorText error={error} />
            <Field id="listing-message" label={t('board.contact')}><textarea value={body} onChange={(e) => setBody(e.target.value)} placeholder={t('msg.write')} /></Field>
            <div className="form-actions"><button id="listing-send" className="btn primary" disabled={!body.trim()} onClick={send}>{t('msg.send')}</button></div>
          </>
        )}
      </div>
    </Modal>
  )
}

function ListingForm({ listing, onClose }: { listing: Listing; onClose: () => void }) {
  const { t, e } = useI18n()
  const [l, setL] = useState<Listing>(listing)
  const [error, setError] = useState<unknown>(null)
  const weapons = useLoad(() => api<Weapon[]>('/api/weapons'))
  const photos = useLoad(() => (l.id ? api<AttachmentMeta[]>(`/api/listings/${l.id}/attachments`) : Promise.resolve([])), [l.id])
  const ref = useRef<HTMLInputElement>(null)
  const str = (k: keyof Listing) => ({ value: (l[k] as string | null | undefined) ?? '', onChange: (ev: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => setL({ ...l, [k]: ev.target.value }) })
  const save = async () => {
    try {
      const body = clean({ category: l.category, title: l.title, description: l.description, calibre: l.calibre, price: l.price, location: l.location, weaponId: l.weaponId, status: l.status })
      const r = l.id ? await api<Listing>(`/api/board/listings/${l.id}`, { method: 'PUT', body }) : await api<Listing>('/api/board/listings', { method: 'POST', body })
      setL(r)
      if (listing.id) onClose()
    } catch (err) {
      setError(err)
    }
  }
  const upload = async (files: FileList | null) => {
    for (const f of Array.from(files ?? [])) {
      const fd = new FormData()
      fd.append('file', f)
      try {
        await api(`/api/listings/${l.id}/attachments`, { method: 'POST', body: fd })
      } catch (err) {
        setError(err)
      }
    }
    photos.reload()
  }
  const remove = async () => {
    if (l.id && confirm(t('common.confirmDelete'))) {
      await api(`/api/board/listings/${l.id}`, { method: 'DELETE' })
      onClose()
    }
  }
  const fromWeapon = (id: string) => {
    const w = weapons.data?.find((x) => String(x.id) === id)
    setL(w ? { ...l, weaponId: w.id, category: 'WEAPON', title: l.title || `${w.make} ${w.model ?? ''}`.trim(), calibre: w.calibre } : { ...l, weaponId: null })
  }
  return (
    <Modal wide title={l.id ? t('board.edit') : t('board.add')} onClose={onClose} footer={
      <>{l.id && <button id="listing-delete" className="btn danger" onClick={remove}>{t('common.delete')}</button>}<span className="spacer" />
        <button id="listing-close" className="btn" onClick={onClose}>{t('common.close')}</button>
        <button id="listing-save" className="btn primary" onClick={save} disabled={!l.title.trim()}>{t('common.save')}</button></>
    }>
      <ErrorText error={error} />
      <div className="form-grid">
        <Field label={t('board.fromWeapon')}>
          <select value={l.weaponId ?? ''} onChange={(ev) => fromWeapon(ev.target.value)}>
            <option value="">—</option>
            {(weapons.data ?? []).filter((w) => w.status === 'OWNED').map((w) => <option key={w.id} value={w.id}>{w.make} {w.model}</option>)}
          </select>
        </Field>
        <Field id="listing-category" label={t('board.category')}>
          <select value={l.category} onChange={(ev) => setL({ ...l, category: ev.target.value as Listing['category'] })}>
            {LISTING_CATEGORIES.map((c) => <option key={c} value={c}>{e('lc', c)}</option>)}
          </select>
        </Field>
        <Field id="listing-title" label={t('board.titleField')} wide><input {...str('title')} /></Field>
        <Field label={t('weapon.calibre')}><input {...str('calibre')} /></Field>
        <Field id="listing-price" label={t('board.price')}><input type="number" min={0} step="0.01" value={l.price ?? ''} onChange={(ev) => setL({ ...l, price: numOrNull(ev.target.value) })} /></Field>
        <Field label={t('board.location')}><input {...str('location')} /></Field>
        {l.id && (
          <Field label={t('board.status')}>
            <select value={l.status ?? 'ACTIVE'} onChange={(ev) => setL({ ...l, status: ev.target.value as Listing['status'] })}>
              {['ACTIVE', 'RESERVED', 'SOLD', 'CLOSED'].map((s) => <option key={s} value={s}>{t(('board.status.' + s) as TKey)}</option>)}
            </select>
          </Field>
        )}
        <Field label={t('board.description')} wide><textarea {...str('description')} /></Field>
      </div>
      {(l.category === 'WEAPON' || l.category === 'PART_PERMIT') && <div style={{ marginTop: 12 }}><Alert tone="warn">{t('board.permitNote')}</Alert></div>}
      {l.id && (
        <div className="stack" style={{ marginTop: 16 }}>
          <div className="row">
            <h3>{t('board.photos')}</h3><span className="spacer" />
            <input ref={ref} type="file" hidden multiple accept="image/jpeg,image/png,image/webp" onChange={(ev) => upload(ev.target.files)} />
            <button className="btn sm" onClick={() => ref.current?.click()}>+ {t('files.addPhoto')}</button>
          </div>
          <div className="photo-grid">
            {(photos.data ?? []).map((p) => (
              <figure key={p.id}>
                <img src={`/api/attachments/${p.id}`} alt="" />
                <button className="photo-del" onClick={async () => { await api(`/api/attachments/${p.id}`, { method: 'DELETE' }); photos.reload() }}>×</button>
              </figure>
            ))}
          </div>
        </div>
      )}
    </Modal>
  )
}

function Wishes({ list, reload, onOpen }: { list: Wish[] | null; reload: () => void; onOpen: (l: Listing) => void }) {
  const { t, e } = useI18n()
  const [w, setW] = useState<Wish>({ keywords: '', notifyEmail: true })
  const [error, setError] = useState<unknown>(null)
  const add = async () => {
    try {
      await api('/api/board/wishes', { method: 'POST', body: clean(w) })
      setW({ keywords: '', notifyEmail: true })
      reload()
    } catch (err) {
      setError(err)
    }
  }
  return (
    <div className="stack">
      <Card title={t('wish.add')}>
        <ErrorText error={error} />
        <div className="form-grid">
          <Field id="wish-keywords" label={t('wish.keywords')}><input value={w.keywords} onChange={(ev) => setW({ ...w, keywords: ev.target.value })} placeholder="glock 17 lader" /></Field>
          <Field label={t('board.category')}>
            <select value={w.category ?? ''} onChange={(ev) => setW({ ...w, category: (ev.target.value || null) as Wish['category'] })}>
              <option value="">—</option>
              {LISTING_CATEGORIES.map((c) => <option key={c} value={c}>{e('lc', c)}</option>)}
            </select>
          </Field>
          <Field label={t('weapon.calibre')}><input value={w.calibre ?? ''} onChange={(ev) => setW({ ...w, calibre: ev.target.value })} /></Field>
          <Field label={t('wish.maxPrice')}><input type="number" min={0} value={w.maxPrice ?? ''} onChange={(ev) => setW({ ...w, maxPrice: numOrNull(ev.target.value) })} /></Field>
        </div>
        <div className="row" style={{ marginTop: 10 }}>
          <Check checked={w.notifyEmail} onChange={(v) => setW({ ...w, notifyEmail: v })}>{t('wish.notify')}</Check>
          <span className="spacer" />
          <button id="wish-add" className="btn primary" disabled={!w.keywords.trim()} onClick={add}>{t('common.add')}</button>
        </div>
      </Card>
      {list && list.length === 0 && <Empty>{t('wish.empty')}</Empty>}
      {list?.map((x) => (
        <Card key={x.id} title={<>{x.keywords} {x.calibre && <Badge tone="neutral">{x.calibre}</Badge>} {(x.newMatches ?? 0) > 0 && <Badge tone="ok">{t('wish.new', { n: x.newMatches ?? 0 })}</Badge>}</>}
          actions={<button className="btn sm ghost" onClick={async () => { await api(`/api/board/wishes/${x.id}`, { method: 'DELETE' }); reload() }}>×</button>}>
          <p className="muted small">{t('wish.matches', { n: x.matches?.length ?? 0 })}</p>
          <Grid list={x.matches ?? []} onOpen={onOpen} />
        </Card>
      ))}
    </div>
  )
}
