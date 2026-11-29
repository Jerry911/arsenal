import { useRef, useState } from 'react'
import { api, downloadFile, type AttachmentMeta } from '../api'
import { useI18n } from '../i18n'
import { Empty, ErrorText, useLoad } from './ui'

/** Photos, documents and links of a weapon or licence. */
export function Files({ target, id, photos = true }: { target: 'weapons' | 'licences'; id: number; photos?: boolean }) {
  const { t, date } = useI18n()
  const { data, reload } = useLoad(() => api<AttachmentMeta[]>(`/api/${target}/${id}/attachments`), [id])
  const [error, setError] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)
  const [link, setLink] = useState({ title: '', url: '' })
  const photoRef = useRef<HTMLInputElement>(null)
  const docRef = useRef<HTMLInputElement>(null)
  const list = data ?? []
  const pics = list.filter((a) => a.kind === 'PHOTO')
  const docs = list.filter((a) => a.kind !== 'PHOTO')

  const upload = async (files: FileList | null, kind: 'PHOTO' | 'DOCUMENT') => {
    if (!files?.length) return
    setBusy(true)
    setError(null)
    try {
      for (const f of Array.from(files)) {
        const fd = new FormData()
        fd.append('file', f)
        fd.append('kind', kind)
        fd.append('title', f.name.replace(/\.[^.]+$/, ''))
        await api(`/api/${target}/${id}/attachments`, { method: 'POST', body: fd })
      }
    } catch (err) {
      setError(err)
    } finally {
      setBusy(false)
      reload()
    }
  }
  const addLink = async () => {
    setError(null)
    try {
      await api(`/api/${target}/${id}/links`, { method: 'POST', body: link })
      setLink({ title: '', url: '' })
      reload()
    } catch (err) {
      setError(err)
    }
  }
  const remove = async (a: AttachmentMeta) => {
    if (!confirm(t('common.confirmDelete'))) return
    await api(`/api/attachments/${a.id}`, { method: 'DELETE' })
    reload()
  }

  return (
    <div className="stack">
      <ErrorText error={error} />
      <p className="muted small">{t('files.hint')}</p>
      {photos && (
        <>
          <div className="row">
            <h3>{t('files.photos', { n: pics.length })}</h3>
            <span className="spacer" />
            <input id="files-photo-input" ref={photoRef} type="file" accept="image/jpeg,image/png,image/webp" multiple hidden onChange={(e) => upload(e.target.files, 'PHOTO')} />
            <button className="btn sm" disabled={busy || pics.length >= 12} onClick={() => photoRef.current?.click()}>+ {t('files.addPhoto')}</button>
          </div>
          {pics.length > 0 && (
            <div id="files-photos" className="photo-grid">
              {pics.map((p) => (
                <figure key={p.id}>
                  <a href={`/api/attachments/${p.id}`} target="_blank" rel="noopener"><img src={`/api/attachments/${p.id}`} alt={p.title ?? ''} loading="lazy" /></a>
                  <button className="photo-del" onClick={() => remove(p)} aria-label={t('common.delete')}>×</button>
                </figure>
              ))}
            </div>
          )}
        </>
      )}
      <div className="row" style={{ marginTop: 6 }}>
        <h3>{t('files.documents')}</h3>
        <span className="spacer" />
        <input id="files-document-input" ref={docRef} type="file" accept="application/pdf,image/*" multiple hidden onChange={(e) => upload(e.target.files, 'DOCUMENT')} />
        <button className="btn sm" disabled={busy} onClick={() => docRef.current?.click()}>+ {t('files.addDocument')}</button>
      </div>
      {docs.length === 0 && !busy && <Empty>{t('files.none')}</Empty>}
      {docs.length > 0 && (
        <table id="files-documents">
          <tbody>
            {docs.map((d) => (
              <tr key={d.id}>
                <td>
                  {d.kind === 'LINK' ? (
                    <a href={d.url} target="_blank" rel="noopener noreferrer">🔗 {d.title || d.url}</a>
                  ) : (
                    <button className="link" onClick={() => downloadFile(`/api/attachments/${d.id}`, d.fileName ?? 'file', true)}>📄 {d.title || d.fileName}</button>
                  )}
                  <div className="cell-sub">{d.kind === 'LINK' ? d.url : `${d.fileName} · ${Math.round((d.sizeBytes ?? 0) / 1024)} kB`} · {date(d.createdAt)}</div>
                </td>
                <td className="actions"><button className="btn sm ghost" onClick={() => remove(d)}>×</button></td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
      <div className="row" style={{ alignItems: 'flex-end' }}>
        <input id="files-link-title" placeholder={t('files.title')} value={link.title} onChange={(e) => setLink({ ...link, title: e.target.value })} style={{ flex: 1, minWidth: 140 }} />
        <input id="files-link-url" placeholder={t('files.url')} value={link.url} onChange={(e) => setLink({ ...link, url: e.target.value })} style={{ flex: 2, minWidth: 180 }} />
        <button id="files-link-add" className="btn sm" disabled={!link.url} onClick={addLink}>+ {t('files.addLink')}</button>
      </div>
    </div>
  )
}
