import { useEffect, useRef, useState } from 'react'
import { api, downloadFile, type Province } from '../api'
import { Alert, Badge, Card, ErrorText, Field, Modal, Page, useLoad } from '../components/ui'
import { useI18n } from '../i18n'

interface Summary {
  province: Province; fileName?: string; uploadedAt?: string; fieldCount: number; mappedCount: number; authorityAddress?: string
  bundled: boolean; customised: boolean; bundledAvailable: boolean
}
interface FieldInfo { name: string; type: string; options: string[]; suggestion?: string }
interface Detail {
  province: Province; fileName?: string; authorityAddress?: string; fields: FieldInfo[]; mapping: Record<string, string>
  keys: { key: string; description: string }[]
  weaponsPerForm?: number | null; weaponPages?: string | null
  bundled: boolean; customised: boolean; bundledAvailable: boolean
  bundledTitle?: string; bundledVersion?: string
}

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
                        <div className="row" style={{ gap: 6 }}>
                          {s.bundled && <Badge tone="ok">{t('tpl.bundled')}</Badge>}
                          {s.customised && <Badge tone="warn">{t('tpl.customised')}</Badge>}
                          <Badge tone={s.mappedCount > 0 ? 'ok' : 'warn'}>{t('admin.fields', { mapped: s.mappedCount, n: s.fieldCount })}</Badge>
                        </div>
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
  const [perForm, setPerForm] = useState('')
  const [pages, setPages] = useState('')
  const [filter, setFilter] = useState('')
  const [error, setError] = useState<unknown>(null)
  const [saved, setSaved] = useState(false)
  const fileRef = useRef<HTMLInputElement>(null)
  const importRef = useRef<HTMLInputElement>(null)

  const apply = (detail: Detail) => {
    setD(detail)
    setMapping(detail.mapping ?? {})
    setAddress(detail.authorityAddress ?? '')
    setPerForm(detail.weaponsPerForm ? String(detail.weaponsPerForm) : '')
    setPages(detail.weaponPages ?? '')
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
      apply(await api<Detail>(`/api/admin/templates/${code}${q}`, {
        method: 'PUT',
        body: { mapping, authorityAddress: address, weaponsPerForm: perForm ? Number(perForm) : null, weaponPages: pages || null },
      }))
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

  const reset = async () => {
    if (d?.fileName && !confirm(t('tpl.resetConfirm'))) return
    setError(null)
    try {
      apply(await api<Detail>(`/api/admin/templates/${code}/reset${q}`, { method: 'POST' }))
    } catch (err) {
      setError(err)
    }
  }

  const keyInfo = new Map(d?.keys.map((k) => [k.key, k.description]))
  const shown = d?.fields.filter((f) => !filter || (f.name + ' ' + (mapping[f.name] ?? '')).toLowerCase().includes(filter.toLowerCase())) ?? []

  const removePdf = async () => {
    if (!confirm(t('common.confirmDelete'))) return
    apply(await api<Detail>(`/api/admin/templates/${code}/pdf${q}`, { method: 'DELETE' }))
  }

  return (
    <Modal wide title={`${e('form', form)} · ${province(code)}`} onClose={onClose} footer={
      <>
        {d?.fileName && <button id="tpl-remove" className="btn danger" onClick={removePdf}>{t('admin.removePdf')}</button>}
        {d?.bundledAvailable && (!d.bundled || d.customised) && <button id="tpl-reset" className="btn" onClick={reset}>{t('tpl.reset')}</button>}
        <span className="spacer" />
        {saved && <Badge tone="ok">{t('common.saved')}</Badge>}
        <button className="btn" onClick={onClose}>{t('common.close')}</button>
        <button id="tpl-save" className="btn primary" onClick={save}>{t('common.save')}</button>
      </>
    }>
      {!d ? <p className="muted">{t('common.loading')}</p> : (
        <div className="stack">
          <ErrorText error={error} />
          {d.bundled && <Alert tone="info">{t('tpl.bundledInfo', { title: d.bundledTitle ?? '', version: d.bundledVersion ?? '' })}{d.customised && <> {t('tpl.bundledCustomised')}</>}</Alert>}
          {!d.bundled && d.bundledAvailable && <Alert tone="info">{t('tpl.bundledAvailable')}</Alert>}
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
          {form === 'MODEL4' && d.fileName && (
            <div className="grid-2">
              <Field id="tpl-per-form" label={t('tpl.weaponsPerForm')} hint={t('tpl.weaponsPerFormHint')}>
                <input type="number" min={1} max={10} value={perForm} onChange={(e) => setPerForm(e.target.value)} />
              </Field>
              <Field id="tpl-pages" label={t('tpl.weaponPages')} hint={t('tpl.weaponPagesHint')}>
                <input value={pages} onChange={(e) => setPages(e.target.value)} placeholder="2" />
              </Field>
            </div>
          )}
          {d.fields.length > 0 && (
            <details className="muted small">
              <summary>{t('tpl.syntaxTitle')}</summary>
              <p>{t('tpl.syntax')}</p>
            </details>
          )}
          {d.fields.length > 0 && (
            <input id="tpl-filter" type="search" placeholder={t('tpl.filter')} value={filter} onChange={(e) => setFilter(e.target.value)} />
          )}
          {d.fields.length > 0 && (
            <div className="table-wrap">
              <datalist id="tpl-keys">
                {d.keys.map((k) => <option key={k.key} value={k.key}>{k.description}</option>)}
              </datalist>
              <table className="mapping-table">
                <thead><tr><th>{t('admin.pdfField')}</th><th>{t('admin.dataKey')}</th></tr></thead>
                <tbody>
                  {shown.map((f) => {
                    const v = mapping[f.name] ?? ''
                    const [group, option] = f.type === 'radio-option' ? [f.name.slice(0, f.name.lastIndexOf('#')), f.options[0]] : [f.name, null]
                    return (
                      <tr key={f.name}>
                        <td>
                          <div className="field-name">{group}</div>
                          <div className="cell-sub">
                            {option !== null ? <>{t('tpl.option')}: <strong>{option}</strong></> : f.type}
                            {option === null && f.options.length > 0 && ` · ${f.options.join(', ')}`}
                          </div>
                        </td>
                        <td>
                          <input
                            className="mapping-input"
                            list="tpl-keys"
                            value={v}
                            placeholder={t('admin.notMapped')}
                            aria-label={f.name}
                            onChange={(e) => setMapping({ ...mapping, [f.name]: e.target.value })}
                          />
                          {keyInfo.has(v) && <div className="cell-sub">{keyInfo.get(v)}</div>}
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
