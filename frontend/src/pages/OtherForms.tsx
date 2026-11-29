import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import {
  api, downloadFile, EFP_ATTACHMENTS, PROVINCES, SSL_CATEGORIES,
  type FormSummary, type Licence, type Model4WeaponItem, type Profile, type Province, type Weapon,
} from '../api'
import { Alert, Card, Check, Empty, ErrorText, Field, Page, useLoad } from '../components/ui'
import { useI18n, type TKey } from '../i18n'
import { emptyWeapon, WeaponEditor } from './Model4'

const today = () => new Date().toISOString().slice(0, 10)

function useBase() {
  const me = useLoad(() => api<{ profile: Profile; missingForModel4: string[] }>('/api/me'))
  const weapons = useLoad(() => api<Weapon[]>('/api/weapons'))
  const licences = useLoad(() => api<Licence[]>('/api/licences'))
  const hasSignature = useLoad(async () => (await api<Response>('/api/me/signature', { raw: true })).status === 200)
  return { me, weapons, licences, hasSignature }
}

function Missing({ fields }: { fields: string[] }) {
  const { t, e } = useI18n()
  if (fields.length === 0) return null
  return (
    <Alert tone="warn">
      <div className="row">
        <span>{t('m4.missing', { fields: fields.map((f) => e('field', f)).join(', ') })}</span>
        <span className="spacer" />
        <Link className="btn sm" to="/profile">{t('dash.completeProfile')}</Link>
      </div>
    </Alert>
  )
}

function History({ type, version }: { type: 'MODEL9' | 'EFP'; version: number }) {
  const { t, date, province } = useI18n()
  const { data, reload } = useLoad(() => api<FormSummary[]>(`/api/forms/${type}/requests`), [version])
  return (
    <Card title={t('forms.history')}>
      {data && data.length === 0 && <Empty>{t('common.none')}</Empty>}
      {data && data.length > 0 && (
        <div className="table-wrap">
          <table>
            <tbody>
              {data.map((r) => (
                <tr key={r.id}>
                  <td>{date(r.createdAt)}</td>
                  <td>{province(r.province)}<div className="cell-sub">{type === 'MODEL9' ? t(('m9.role.' + r.reason) as TKey) : t(('efp.type.' + r.reason) as TKey)}</div></td>
                  <td>{r.firstWeapon}<div className="cell-sub">{t('m4.weapons', { n: r.weaponCount })}</div></td>
                  <td className="actions">
                    <button className="btn sm" onClick={() => downloadFile(`/api/forms/requests/${r.id}/pdf`, 'form.pdf', true)}>PDF</button>{' '}
                    <button className="btn sm ghost" onClick={async () => {
                      if (!confirm(t('common.confirmDelete'))) return
                      await api(`/api/forms/requests/${r.id}`, { method: 'DELETE' })
                      reload()
                    }}>×</button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </Card>
  )
}

function WeaponList({ items, setItems, inventory, allowNew = true }: {
  items: Model4WeaponItem[]; setItems: (w: Model4WeaponItem[]) => void; inventory: Weapon[]; allowNew?: boolean
}) {
  const { t } = useI18n()
  return (
    <div>
      {items.map((w, i) => (
        <WeaponEditor key={i} index={i} item={w} inventory={inventory}
          onChange={(nw) => setItems(items.map((x, j) => (j === i ? { ...nw, saveToInventory: false } : x)))}
          onRemove={() => setItems(items.filter((_, j) => j !== i))} />
      ))}
      {allowNew && items.length < 6 && <button className="btn" style={{ marginTop: 10 }} onClick={() => setItems([...items, { ...emptyWeapon(), saveToInventory: false }])}>+ {t('weapon.add')}</button>}
    </div>
  )
}

// ---------------- Model 9 ----------------

interface Party { lastName?: string; firstName?: string; birthDate?: string; birthPlace?: string; nationalNumber?: string; street?: string; houseNumber?: string; box?: string; postalCode?: string; city?: string }

export function Model9Page() {
  const { t, e, province } = useI18n()
  const { me, weapons, licences, hasSignature } = useBase()
  const [role, setRole] = useState<'TRANSFEROR' | 'ACQUIRER'>('TRANSFEROR')
  const [prov, setProv] = useState<Province>('ANTWERPEN')
  const [other, setOther] = useState<Party>({})
  const [lic, setLic] = useState({ type: 'SPORT_SHOOTER_LICENCE', number: '', expiry: '', categories: '' })
  const [items, setItems] = useState<Model4WeaponItem[]>([])
  const [date, setDate] = useState(today())
  const [place, setPlace] = useState('')
  const [updateInventory, setUpdateInventory] = useState(true)
  const [sign, setSign] = useState(false)
  const [error, setError] = useState<unknown>(null)
  const [version, setVersion] = useState(0)

  useEffect(() => {
    if (me.data) {
      setProv(me.data.profile.province ?? 'ANTWERPEN')
      setPlace(me.data.profile.city ?? '')
    }
  }, [me.data])
  // when I am the acquirer, my own licence goes on the form
  useEffect(() => {
    if (role === 'ACQUIRER' && licences.data) {
      const l = licences.data.find((x) => x.type === 'SPORT_SHOOTER_LICENCE' || x.type === 'PROVISIONAL_SPORT_SHOOTER_LICENCE' || x.type === 'HUNTING_PERMIT')
      if (l) setLic({ type: l.type, number: l.number ?? '', expiry: l.expiresOn ?? '', categories: l.categories ?? '' })
    }
  }, [role, licences.data])

  const p = (k: keyof Party) => ({ value: other[k] ?? '', onChange: (e: React.ChangeEvent<HTMLInputElement>) => setOther({ ...other, [k]: e.target.value }) })
  const generate = async () => {
    setError(null)
    try {
      const r = await api<FormSummary>('/api/forms/MODEL9/requests', {
        method: 'POST', body: {
          province: prov, role, otherParty: Object.fromEntries(Object.entries(other).map(([k, v]) => [k, v || null])),
          acquirerLicenceType: lic.type, acquirerLicenceNumber: lic.number || null, acquirerLicenceExpiry: lic.expiry || null,
          acquirerCategories: lic.categories || null, weapons: items, transferDate: date || null, place, updateInventory, signApplicant: sign,
        },
      })
      setVersion((v) => v + 1)
      weapons.reload()
      await downloadFile(`/api/forms/requests/${r.id}/pdf`, 'model9.pdf', true)
    } catch (err) {
      setError(err)
    }
  }

  return (
    <Page title={t('m9.title')} intro={t('m9.intro')}>
      <Missing fields={me.data?.missingForModel4 ?? []} />
      <Card>
        <div className="stack">
          <div className="form-grid">
            <Field label={t('m9.role')}>
              <select value={role} onChange={(e) => setRole(e.target.value as typeof role)}>
                <option value="TRANSFEROR">{t('m9.role.TRANSFEROR')}</option>
                <option value="ACQUIRER">{t('m9.role.ACQUIRER')}</option>
              </select>
            </Field>
            <Field label={t('profile.province')} hint={t('m4.provinceHint')}>
              <select value={prov} onChange={(e) => setProv(e.target.value as Province)}>
                {PROVINCES.map((c) => <option key={c} value={c}>{province(c)}</option>)}
              </select>
            </Field>
          </div>
          <h3>{t(('m9.other.' + role) as TKey)}</h3>
          <div className="form-grid">
            <Field label={t('auth.lastName')}><input {...p('lastName')} /></Field>
            <Field label={t('auth.firstName')}><input {...p('firstName')} /></Field>
            <Field label={t('profile.birthDate')}><input type="date" {...p('birthDate')} /></Field>
            <Field label={t('profile.birthPlace')}><input {...p('birthPlace')} /></Field>
            <Field label={t('profile.nationalNumber')}><input {...p('nationalNumber')} className="mono" /></Field>
            <Field label={t('profile.street')}><input {...p('street')} /></Field>
            <Field label={t('profile.houseNumber')}><input {...p('houseNumber')} /></Field>
            <Field label={t('profile.box')}><input {...p('box')} /></Field>
            <Field label={t('profile.postalCode')}><input {...p('postalCode')} /></Field>
            <Field label={t('profile.city')}><input {...p('city')} /></Field>
          </div>
          <h3>{t('m9.licence')}</h3>
          <div className="form-grid">
            <Field label={t('m9.licenceType')}>
              <select value={lic.type} onChange={(e) => setLic({ ...lic, type: e.target.value })}>
                {['SPORT_SHOOTER_LICENCE', 'PROVISIONAL_SPORT_SHOOTER_LICENCE', 'HUNTING_PERMIT'].map((x) => <option key={x} value={x}>{e('lt', x)}</option>)}
              </select>
            </Field>
            <Field label={t('licence.number')}><input value={lic.number} onChange={(e) => setLic({ ...lic, number: e.target.value })} /></Field>
            <Field label={t('licence.expiresOn')}><input type="date" value={lic.expiry} onChange={(e) => setLic({ ...lic, expiry: e.target.value })} /></Field>
            {lic.type !== 'HUNTING_PERMIT' && (
              <Field label={t('licence.categories')} hint={t('licence.categoriesHint')}>
                <input value={lic.categories} placeholder={SSL_CATEGORIES.join(',')} onChange={(e) => setLic({ ...lic, categories: e.target.value.toUpperCase() })} />
              </Field>
            )}
          </div>
          <h3>{t('m9.weapons')}</h3>
          <WeaponList items={items} setItems={setItems} inventory={role === 'TRANSFEROR' ? weapons.data ?? [] : []} />
          <div className="form-grid">
            <Field label={t('m9.transferDate')}><input type="date" value={date} onChange={(e) => setDate(e.target.value)} /></Field>
            <Field label={t('m4.place')}><input value={place} onChange={(e) => setPlace(e.target.value)} /></Field>
          </div>
          <Check checked={updateInventory} onChange={setUpdateInventory}>{t('m9.updateInventory')}</Check>
          {hasSignature.data && <Check checked={sign} onChange={setSign}>{t('m4.signWithMine')}</Check>}
          <ErrorText error={error} />
          <div className="form-actions">
            <button className="btn brass" disabled={items.length === 0 || items.some((w) => !w.make.trim()) || !other.lastName} onClick={generate}>{t('forms.generate')}</button>
          </div>
        </div>
      </Card>
      <History type="MODEL9" version={version} />
    </Page>
  )
}

// ---------------- European firearms pass ----------------

export function EfpPage() {
  const { t, e, province } = useI18n()
  const { me, weapons, licences, hasSignature } = useBase()
  const [prov, setProv] = useState<Province>('ANTWERPEN')
  const [type, setType] = useState<'NEW' | 'MODIFY' | 'RENEWAL'>('NEW')
  const [pass, setPass] = useState({ number: '', expiry: '' })
  const [add, setAdd] = useState<Model4WeaponItem[]>([])
  const [remove, setRemove] = useState<Model4WeaponItem[]>([])
  const [attachments, setAttachments] = useState<string[]>(['PHOTO', 'ID_COPY', 'LICENCE_COPIES'])
  const [place, setPlace] = useState('')
  const [date, setDate] = useState(today())
  const [sign, setSign] = useState(false)
  const [error, setError] = useState<unknown>(null)
  const [version, setVersion] = useState(0)

  useEffect(() => {
    if (me.data) {
      setProv(me.data.profile.province ?? 'ANTWERPEN')
      setPlace(me.data.profile.city ?? '')
    }
  }, [me.data])
  useEffect(() => {
    const efp = licences.data?.find((l) => l.type === 'EUROPEAN_FIREARMS_PASS')
    if (efp) {
      setPass({ number: efp.number ?? '', expiry: efp.expiresOn ?? '' })
      setType('MODIFY')
    }
  }, [licences.data])

  const generate = async () => {
    setError(null)
    try {
      const r = await api<FormSummary>('/api/forms/EFP/requests', {
        method: 'POST', body: {
          province: prov, requestType: type, passNumber: pass.number || null, passExpiry: pass.expiry || null,
          add, remove, place, date: date || null, attachments, signApplicant: sign,
        },
      })
      setVersion((v) => v + 1)
      await downloadFile(`/api/forms/requests/${r.id}/pdf`, 'efp.pdf', true)
    } catch (err) {
      setError(err)
    }
  }

  return (
    <Page title={t('efp.title')} intro={t('efp.intro')}>
      <Missing fields={me.data?.missingForModel4 ?? []} />
      <Card>
        <div className="stack">
          <div className="form-grid">
            <Field label={t('profile.province')}>
              <select value={prov} onChange={(ev) => setProv(ev.target.value as Province)}>
                {PROVINCES.map((c) => <option key={c} value={c}>{province(c)}</option>)}
              </select>
            </Field>
            <Field label={t('efp.requestType')}>
              <select value={type} onChange={(ev) => setType(ev.target.value as typeof type)}>
                {(['NEW', 'MODIFY', 'RENEWAL'] as const).map((x) => <option key={x} value={x}>{t(('efp.type.' + x) as TKey)}</option>)}
              </select>
            </Field>
            {type !== 'NEW' && (
              <>
                <Field label={t('efp.passNumber')}><input value={pass.number} onChange={(ev) => setPass({ ...pass, number: ev.target.value })} /></Field>
                <Field label={t('efp.passExpiry')}><input type="date" value={pass.expiry} onChange={(ev) => setPass({ ...pass, expiry: ev.target.value })} /></Field>
              </>
            )}
          </div>
          <h3>{t('efp.add')}</h3>
          <WeaponList items={add} setItems={setAdd} inventory={weapons.data ?? []} />
          {type !== 'NEW' && (
            <>
              <h3>{t('efp.remove')}</h3>
              <WeaponList items={remove} setItems={setRemove} inventory={weapons.data ?? []} />
            </>
          )}
          <h3>{t('efp.attachments')}</h3>
          <div className="grid-2" style={{ gap: 8 }}>
            {EFP_ATTACHMENTS.map((a) => (
              <Check key={a} checked={attachments.includes(a)} onChange={(v) => setAttachments(v ? [...attachments, a] : attachments.filter((x) => x !== a))}>{e('efa', a)}</Check>
            ))}
          </div>
          <div className="form-grid">
            <Field label={t('m4.place')}><input value={place} onChange={(ev) => setPlace(ev.target.value)} /></Field>
            <Field label={t('m4.date')}><input type="date" value={date} onChange={(ev) => setDate(ev.target.value)} /></Field>
          </div>
          {hasSignature.data && <Check checked={sign} onChange={setSign}>{t('m4.signWithMine')}</Check>}
          <ErrorText error={error} />
          <div className="form-actions">
            <button className="btn brass" disabled={add.some((w) => !w.make.trim()) || remove.some((w) => !w.make.trim())} onClick={generate}>{t('forms.generate')}</button>
          </div>
        </div>
      </Card>
      <History type="EFP" version={version} />
    </Page>
  )
}
