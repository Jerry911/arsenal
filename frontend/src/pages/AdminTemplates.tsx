import { useEffect, useRef, useState } from 'react'
import { api, downloadFile, type Province } from '../api'
import { Alert, Badge, Card, ErrorText, Field, Modal, Page, useLoad } from '../components/ui'
import { useI18n } from '../i18n'

interface Summary { province: Province; fileName?: string; uploadedAt?: string; fieldCount: number; mappedCount: number; authorityAddress?: string }
interface FieldInfo { name: string; type: string; options: string[]; suggestion?: string }
interface Detail { province: Province; fileName?: string; authorityAddress?: string; fields: FieldInfo[]; mapping: Record<string, string>; keys: { key: string; description: string }[] }

type Form = 'MODEL4' | 'MODEL9' | 'EFP'

export default function AdminTemplates() {
  const { t, e, province, date } = useI18n()
  const [form, setForm] = useState<Form>('MODEL4')
  const { data, reload } = useLoad(() => api<Summary[]>(`/api/admin/templates?form=${form}`), [form])
  const [open, setOpen] = useState<Province | null>(null)

  return (
    <Page title={t('admin.templates')} intro={t('admin.templatesInfo')}>
      <div className="tabs">
        {(['MODEL4', 'MODEL9', 'EFP'] as Form[]).map((f) => <button key={f} className={form === f ? 'active' : ''} onClick={() => setForm(f)}>{e('form', f)}</button>)}
      </div>
      <Card>
        <div className="table-wrap">
          <table>
            <thead><tr><th>{t('profile.province')}</th><th>PDF</th><th></th></tr></thead>
            <tbody>
              {data?.map((s) => (
                <tr key={s.province} className="clickable" onClick={() => setOpen(s.province)}>
                  <td><div className="cell-title">{province(s.province)}</div>{s.authorityAddress && <div className="cell-sub">{s.authorityAddress.split('\n')[0]}</div>}</td>
                  <td>
                    {s.fileName ? (
                      <>
                        <Badge tone={s.mappedCount > 0 ? 'ok' : 'warn'}>{t('admin.fields', { mapped: s.mappedCount, n: s.fieldCount })}</Badge>
                        <div className="cell-sub">{s.fileName} · {date(s.uploadedAt)}</div>
                      </>
                    ) : (
                      <Badge tone="neutral">{t('admin.noTemplate')}</Badge>
                    )}
                  </td>
                  <td className="actions"><button className="btn sm">{t('admin.mapping')}</button></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </Card>
      {open && <TemplateEditor province={open} form={form} onClose={() => { setOpen(null); reload() }} />}
    </Page>
  )
}

function TemplateEditor({ province: code, form, onClose }: { province: Province; form: Form; onClose: () => void }) {
  const { t, e, province } = useI18n()
  const q = `?form=${form}`
  const [d, setD] = useState<Detail | null>(null)
  const [mapping, setMapping] = useState<Record<string, string>>({})
  const [address, setAddress] = useState('')
  const [error, setError] = useState<unknown>(null)
  const [saved, setSaved] = useState(false)
  const fileRef = useRef<HTMLInputElement>(null)
  const importRef = useRef<HTMLInputElement>(null)

  const apply = (detail: Detail) => {
    setD(detail)
    setMapping(detail.mapping ?? {})
    setAddress(detail.authorityAddress ?? '')
  }

  useEffect(() => {
    api<Detail>(`/api/admin/templates/${code}${q}`).then(apply, setError)
  }, [code, q])

  const upload = async (file: File) => {
    setError(null)
    const fd = new FormData()
    fd.append('file', file)
    try {
      apply(await api<Detail>(`/api/admin/templates/${code}/pdf${q}`, { method: 'POST', body: fd }))
    } catch (err) {
      setError(err)
    }
  }

  const save = async () => {
    setError(null)
    try {
      apply(await api<Detail>(`/api/admin/templates/${code}${q}`, { method: 'PUT', body: { mapping, authorityAddress: address } }))
      setSaved(true)
      setTimeout(() => setSaved(false), 2500)
    } catch (err) {
      setError(err)
    }
  }

  const importMapping = async (file: File) => {
    try {
      const json = JSON.parse(await file.text())
      const m = (json.mapping ?? json) as Record<string, string>
      const fieldNames = new Set(d?.fields.map((f) => f.name))
      setMapping({ ...mapping, ...Object.fromEntries(Object.entries(m).filter(([k]) => fieldNames.has(k))) })
      if (json.authorityAddress && !address) setAddress(json.authorityAddress)
    } catch (err) {
      setError(err)
    }
  }

  const removePdf = async () => {
    if (!confirm(t('common.confirmDelete'))) return
    apply(await api<Detail>(`/api/admin/templates/${code}/pdf${q}`, { method: 'DELETE' }))
  }

  return (
    <Modal wide title={`${e('form', form)} · ${province(code)}`} onClose={onClose} footer={
      <>
        {d?.fileName && <button className="btn danger" onClick={removePdf}>{t('admin.removePdf')}</button>}
        <span className="spacer" />
        {saved && <Badge tone="ok">{t('common.saved')}</Badge>}
        <button className="btn" onClick={onClose}>{t('common.close')}</button>
        <button className="btn primary" onClick={save}>{t('common.save')}</button>
      </>
    }>
      {!d ? <p className="muted">{t('common.loading')}</p> : (
        <div className="stack">
          <ErrorText error={error} />
          <Field label={t('admin.authorityAddress')}>
            <textarea value={address} onChange={(e) => setAddress(e.target.value)} style={{ minHeight: 70 }} />
          </Field>
          <div className="row">
            <input ref={fileRef} type="file" accept="application/pdf" hidden onChange={(e) => e.target.files?.[0] && upload(e.target.files[0])} />
            <input ref={importRef} type="file" accept="application/json" hidden onChange={(e) => e.target.files?.[0] && importMapping(e.target.files[0])} />
            <button className="btn" onClick={() => fileRef.current?.click()}>{d.fileName ? t('admin.replace') : t('admin.upload')}</button>
            {d.fileName && (
              <>
                <span className="muted small">{d.fileName}</span>
                <span className="spacer" />
                <button className="btn sm ghost" onClick={() => downloadFile(`/api/admin/templates/${code}/original${q}`, 'original.pdf', true)}>{t('admin.original')}</button>
                <button className="btn sm ghost" onClick={() => importRef.current?.click()}>{t('admin.importMapping')}</button>
                <button className="btn sm ghost" onClick={() => downloadFile(`/api/admin/templates/${code}/mapping.json${q}`, 'mapping.json')}>{t('admin.exportMapping')}</button>
                <button className="btn sm brass" onClick={async () => { await save(); downloadFile(`/api/admin/templates/${code}/test${q}`, 'test.pdf', true) }}>{t('admin.test')}</button>
              </>
            )}
          </div>
          {d.fields.length === 0 && !d.fileName && <Alert tone="info">{t('admin.templatesInfo')}</Alert>}
          {d.fields.length > 0 && (
            <div className="table-wrap">
              <table className="mapping-table">
                <thead><tr><th>{t('admin.pdfField')}</th><th>{t('admin.dataKey')}</th></tr></thead>
                <tbody>
                  {d.fields.map((f) => {
                    const v = mapping[f.name] ?? ''
                    const literal = v.startsWith('=')
                    return (
                      <tr key={f.name}>
                        <td><div className="field-name">{f.name}</div><div className="cell-sub">{f.type}{f.options.length > 0 && ` · ${f.options.join(', ')}`}</div></td>
                        <td>
                          <div className="row" style={{ flexWrap: 'nowrap' }}>
                            <select value={literal ? '=' : v} onChange={(e) => setMapping({ ...mapping, [f.name]: e.target.value === '=' ? '=' : e.target.value })}>
                              <option value="">{t('admin.notMapped')}</option>
                              <option value="=">{t('admin.literal')}</option>
                              {d.keys
                                .filter((k) => k.key === 'sign.signatureImage' ? f.type === 'text' || f.type === 'button' : (f.type === 'checkbox' || f.type === 'radio') === k.key.includes('.is.') || f.type === 'choice')
                                .map((k) => <option key={k.key} value={k.key}>{k.description} — {k.key}</option>)}
                            </select>
                            {literal && (
                              <input value={v.slice(1)} onChange={(e) => setMapping({ ...mapping, [f.name]: '=' + e.target.value })} style={{ maxWidth: 200 }} />
                            )}
                          </div>
                        </td>
                      </tr>
                    )
                  })}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}
    </Modal>
  )
}
