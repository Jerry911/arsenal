import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import {
  ACTION_TYPES, api, ATTACHMENTS, downloadFile, MODEL4_REASONS, PROVINCES, WEAPON_CATEGORIES,
  type HouseholdMember, type Licence, type Model4Payload, type Model4Summary, type Model4WeaponItem, type Profile, type Province, type Weapon,
} from '../api'
import { Alert, Badge, Card, Check, Empty, ErrorText, Field, numOrNull, Page, useLoad } from '../components/ui'
import { useI18n, type TKey } from '../i18n'

interface ProvinceInfo { code: Province; nameNl: string; nameFr: string; formLanguage: string; officialTemplate: boolean }

const DEFAULT_ATTACHMENTS: Record<string, string[]> = {
  SPORT_SHOOTING: ['ID_COPY', 'MEDICAL_CERTIFICATE', 'SPORT_LICENCE_COPY', 'CLUB_MEMBERSHIP', 'COHABITANT_CONSENT'],
  HUNTING: ['ID_COPY', 'MEDICAL_CERTIFICATE', 'HUNTING_PERMIT_COPY', 'COHABITANT_CONSENT'],
  PASSIVE_POSSESSION: ['ID_COPY', 'PREVIOUS_LICENCE', 'COHABITANT_CONSENT'],
}
export const defaultAttachments = (reason: string) =>
  DEFAULT_ATTACHMENTS[reason] ?? ['ID_COPY', 'MEDICAL_CERTIFICATE', 'THEORY_PRACTICAL_EXAM', 'COHABITANT_CONSENT']

export const emptyWeapon = (): Model4WeaponItem => ({ category: 'PISTOL', actionType: 'SEMI_AUTOMATIC', make: '', saveToInventory: true })

function newPayload(province: Province | null | undefined): Model4Payload {
  return {
    province: province ?? 'ANTWERPEN',
    reason: 'SPORT_SHOOTING',
    weapons: [emptyWeapon()],
    seller: { type: 'DEALER' },
    attachments: defaultAttachments('SPORT_SHOOTING'),
    date: new Date().toISOString().slice(0, 10),
  }
}

const STEPS: TKey[] = ['m4.step.applicant', 'm4.step.weapons', 'm4.step.reason', 'm4.step.finish']

export default function Model4() {
  const { t, e, date, province } = useI18n()
  const me = useLoad(() => api<{ profile: Profile; missingForModel4: string[] }>('/api/me'))
  const provinces = useLoad(() => api<ProvinceInfo[]>('/api/model4/provinces'))
  const weapons = useLoad(() => api<Weapon[]>('/api/weapons'))
  const licences = useLoad(() => api<Licence[]>('/api/licences'))
  const history = useLoad(() => api<Model4Summary[]>('/api/model4/requests'))
  const household = useLoad(() => api<HouseholdMember[]>('/api/household'))
  const hasSignature = useLoad(async () => (await api<Response>('/api/me/signature', { raw: true })).status === 200)

  const [step, setStep] = useState(0)
  const [p, setP] = useState<Model4Payload | null>(null)
  const [error, setError] = useState<unknown>(null)
  const [done, setDone] = useState<Model4Summary | null>(null)
  const [busy, setBusy] = useState(false)

  // initialise once profile and licences are known
  useEffect(() => {
    if (p || !me.data || !licences.data) return
    const prof = me.data.profile
    const ssl = licences.data.filter((l) => l.type === 'SPORT_SHOOTER_LICENCE' || l.type === 'PROVISIONAL_SPORT_SHOOTER_LICENCE')
      .sort((a, b) => (b.expiresOn ?? '').localeCompare(a.expiresOn ?? ''))[0]
    const hunting = licences.data.find((l) => l.type === 'HUNTING_PERMIT')
    setP({
      ...newPayload(prof.province),
      sportLicenceNumber: ssl?.number ?? '',
      sportLicenceExpiry: ssl?.expiresOn ?? null,
      huntingPermitNumber: hunting?.number ?? '',
      place: prof.city ?? '',
    })
  }, [me.data, licences.data, p])

  if (!p || !me.data) return <Page title={t('m4.title')}><p className="muted">{t('common.loading')}</p></Page>

  const set = (patch: Partial<Model4Payload>) => setP({ ...p, ...patch })
  const prov = provinces.data?.find((x) => x.code === p.province)
  const prof = me.data.profile
  const missing = me.data.missingForModel4

  const canNext =
    step === 0 ? missing.length === 0 :
    step === 1 ? p.weapons.length > 0 && p.weapons.every((w) => w.make.trim()) :
    true

  const generate = async () => {
    setBusy(true)
    setError(null)
    try {
      const body = { ...p, sportLicenceExpiry: p.sportLicenceExpiry || null, date: p.date || null }
      const r = await api<Model4Summary>('/api/model4/requests', { method: 'POST', body })
      setDone(r)
      history.reload()
      weapons.reload()
      await downloadFile(`/api/model4/requests/${r.id}/pdf`, 'model4.pdf', true)
    } catch (err) {
      setError(err)
    } finally {
      setBusy(false)
    }
  }

  const restart = (from?: Model4Payload) => {
    setDone(null)
    setStep(0)
    setP(from ? { ...from, weapons: from.weapons.map((w) => ({ ...w, saveToInventory: false })), date: new Date().toISOString().slice(0, 10) } : null)
    window.scrollTo({ top: 0 })
  }

  return (
    <Page title={t('m4.title')} intro={t('m4.intro')}>
      {done ? (
        <Card>
          <div className="checkin-hero">
            <div id="m4-done" className="status"><strong>{t('m4.generated')}</strong></div>
            <div className="row" style={{ justifyContent: 'center' }}>
              <button className="btn primary big" onClick={() => downloadFile(`/api/model4/requests/${done.id}/pdf`, 'model4.pdf', true)}>{t('m4.view')}</button>
              <button className="btn big" onClick={() => downloadFile(`/api/model4/requests/${done.id}/pdf?download=true`, 'model4.pdf')}>{t('common.download')}</button>
            </div>
            <p className="muted small" style={{ maxWidth: 620, margin: '20px auto 0' }}>{t('m4.disclaimer')}</p>
            <button className="btn ghost" onClick={() => restart()}>{t('m4.new')}</button>
          </div>
        </Card>
      ) : (
        <Card>
          <ol className="steps">
            {STEPS.map((s, i) => (
              <li key={s} className={i < step ? 'done' : i === step ? 'current' : ''}>{t(s)}</li>
            ))}
          </ol>
          <div style={{ marginTop: 20 }}>
            {step === 0 && (
              <div className="stack">
                <div className="form-grid">
                  <Field id="m4-province" label={t('m4.province')} hint={t('m4.provinceHint')}>
                    <select value={p.province} onChange={(ev) => set({ province: ev.target.value as Province })}>
                      {PROVINCES.map((c) => <option key={c} value={c}>{province(c)}</option>)}
                    </select>
                  </Field>
                  {p.province === 'BRUSSELS' && (
                    <Field label={t('m4.formLanguage')}>
                      <select value={p.language ?? ''} onChange={(ev) => set({ language: (ev.target.value || null) as 'nl' | 'fr' | null })}>
                        <option value="">—</option>
                        <option value="nl">Nederlands</option>
                        <option value="fr">Français</option>
                      </select>
                    </Field>
                  )}
                  <div className="field">
                    <span className="label">PDF</span>
                    <div>{prov?.officialTemplate ? <Badge tone="ok">{t('m4.official')}</Badge> : <Badge tone="neutral">{t('m4.builtin')}</Badge>}</div>
                  </div>
                </div>
                <h3>{t('m4.checkData')}</h3>
                <dl className="summary-list">
                  <dt>{t('auth.lastName')}</dt><dd>{prof.lastName} {prof.firstName}</dd>
                  <dt>{t('profile.birthDate')}</dt><dd>{prof.birthPlace} {date(prof.birthDate)}</dd>
                  <dt>{t('profile.nationalNumber')}</dt><dd className="mono">{prof.nationalNumber}</dd>
                  <dt>{t('profile.nationality')}</dt><dd>{prof.nationality}</dd>
                  <dt>{t('profile.profession')}</dt><dd>{prof.profession}</dd>
                  <dt>{t('profile.address')}</dt><dd>{[prof.street, prof.houseNumber, prof.box && `bus ${prof.box}`].filter(Boolean).join(' ')}, {prof.postalCode} {prof.city}</dd>
                  <dt>{t('profile.contact')}</dt><dd>{[prof.phone, prof.mobile, prof.email].filter(Boolean).join(' · ')}</dd>
                </dl>
                {missing.length > 0 ? (
                  <Alert tone="warn">
                    <div className="row">
                      <span>{t('m4.missing', { fields: missing.map((f) => e('field', f)).join(', ') })}</span>
                      <span className="spacer" />
                      <Link className="btn sm" to="/profile">{t('dash.completeProfile')}</Link>
                    </div>
                  </Alert>
                ) : (
                  <Alert id="m4-profile-ok" tone="ok">{t('m4.profileOk')}</Alert>
                )}
              </div>
            )}

            {step === 1 && (
              <div>
                {p.weapons.map((w, i) => (
                  <WeaponEditor key={i} index={i} item={w} inventory={weapons.data ?? []}
                    onChange={(nw) => set({ weapons: p.weapons.map((x, j) => (j === i ? nw : x)) })}
                    onRemove={p.weapons.length > 1 ? () => set({ weapons: p.weapons.filter((_, j) => j !== i) }) : undefined} />
                ))}
                {p.weapons.length < 6 && (
                  <button className="btn" style={{ marginTop: 12 }} onClick={() => set({ weapons: [...p.weapons, emptyWeapon()] })}>+ {t('weapon.add')}</button>
                )}
              </div>
            )}

            {step === 2 && (
              <div className="stack">
                <h3>{t('m4.reason')}</h3>
                <div className="choice-list">
                  {MODEL4_REASONS.map((r) => (
                    <label key={r} className={'choice' + (p.reason === r ? ' selected' : '')}>
                      <input id={'m4-reason-' + r} type="radio" checked={p.reason === r} onChange={() => set({ reason: r, attachments: defaultAttachments(r) })} />
                      <span>{e('r', r)}</span>
                    </label>
                  ))}
                </div>
                <Field label={t('m4.reasonDetails')}>
                  <input value={p.reasonDetails ?? ''} onChange={(ev) => set({ reasonDetails: ev.target.value })} />
                </Field>
                <h3 style={{ marginTop: 10 }}>{t('m4.seller')}</h3>
                <div className="form-grid">
                  <Field label={t('m4.sellerType')}>
                    <select value={p.seller.type} onChange={(ev) => set({ seller: { ...p.seller, type: ev.target.value } })}>
                      {['DEALER', 'PRIVATE', 'INHERITANCE', 'OTHER'].map((s) => <option key={s} value={s}>{t(('seller.' + s) as TKey)}</option>)}
                    </select>
                  </Field>
                  <Field id="m4-seller-name" label={t('m4.sellerName')}><input value={p.seller.name ?? ''} onChange={(ev) => set({ seller: { ...p.seller, name: ev.target.value } })} /></Field>
                  {p.seller.type === 'DEALER' && (
                    <Field label={t('m4.sellerApproval')}><input value={p.seller.approvalNumber ?? ''} onChange={(ev) => set({ seller: { ...p.seller, approvalNumber: ev.target.value } })} /></Field>
                  )}
                  <Field label={t('m4.sellerAddress')} wide><input value={p.seller.address ?? ''} onChange={(ev) => set({ seller: { ...p.seller, address: ev.target.value } })} /></Field>
                </div>
                <h3 style={{ marginTop: 10 }}>{t('nav.licences')}</h3>
                <div className="form-grid">
                  <Field label={t('m4.ssl')}><input value={p.sportLicenceNumber ?? ''} onChange={(ev) => set({ sportLicenceNumber: ev.target.value })} /></Field>
                  <Field label={t('m4.sslExpiry')}><input type="date" value={p.sportLicenceExpiry ?? ''} onChange={(ev) => set({ sportLicenceExpiry: ev.target.value })} /></Field>
                  <Field label={t('m4.club')}><input value={p.clubName ?? ''} onChange={(ev) => set({ clubName: ev.target.value })} /></Field>
                  {p.reason === 'HUNTING' && (
                    <Field label={t('m4.hunting')}><input value={p.huntingPermitNumber ?? ''} onChange={(ev) => set({ huntingPermitNumber: ev.target.value })} /></Field>
                  )}
                </div>
              </div>
            )}

            {step === 3 && (
              <div className="stack">
                <h3>{t('m4.attachments')}</h3>
                <div className="grid-2" style={{ gap: 8 }}>
                  {ATTACHMENTS.map((a) => (
                    <Check key={a} checked={p.attachments.includes(a)}
                      onChange={(v) => set({ attachments: v ? [...p.attachments, a] : p.attachments.filter((x) => x !== a) })}>
                      {e('att', a)}
                    </Check>
                  ))}
                </div>
                <div className="form-grid" style={{ marginTop: 8 }}>
                  <Field label={t('m4.place')}><input value={p.place ?? ''} onChange={(ev) => set({ place: ev.target.value })} /></Field>
                  <Field label={t('m4.date')}><input type="date" value={p.date ?? ''} onChange={(ev) => set({ date: ev.target.value })} /></Field>
                  <Field label={t('m4.remarks')} wide><textarea value={p.remarks ?? ''} onChange={(ev) => set({ remarks: ev.target.value })} /></Field>
                </div>
                <h3 style={{ marginTop: 8 }}>{t('m4.cohabitants')}</h3>
                {(household.data ?? []).filter((m) => m.adult).length === 0 ? <p className="muted small">{t('m4.noCohabitants')}</p> : (
                  <div className="grid-2" style={{ gap: 8 }}>
                    {(household.data ?? []).filter((m) => m.adult).map((m) => (
                      <Check key={m.id} id={'m4-cohabitant-' + m.id} checked={(p.cohabitantIds ?? []).includes(m.id!)}
                        onChange={(v) => set({ cohabitantIds: v ? [...(p.cohabitantIds ?? []), m.id!] : (p.cohabitantIds ?? []).filter((x) => x !== m.id) })}>
                        {m.firstName} {m.lastName} {m.hasSignature ? '✍️' : ''}
                      </Check>
                    ))}
                  </div>
                )}
                {hasSignature.data ? (
                  <Check id="m4-sign" checked={!!p.signApplicant} onChange={(v) => set({ signApplicant: v })}>{t('m4.signWithMine')}</Check>
                ) : <p className="muted small">{t('m4.noSignature')}</p>}
                {prov?.officialTemplate && (
                  <Check checked={!!p.builtInLayout} onChange={(v) => set({ builtInLayout: v })}>{t('m4.forceBuiltin')}</Check>
                )}
                <Alert tone="info">{t('m4.disclaimer')}</Alert>
                <ErrorText error={error} />
              </div>
            )}
          </div>
          <div className="form-actions">
            {step > 0 && <button id="m4-back" className="btn" onClick={() => setStep(step - 1)}>{t('common.back')}</button>}
            {step < 3 && <button id="m4-next" className="btn primary" disabled={!canNext} onClick={() => setStep(step + 1)}>{t('common.next')}</button>}
            {step === 3 && <button id="m4-generate" className="btn brass" disabled={busy} onClick={generate}>{t('m4.generate')}</button>}
          </div>
        </Card>
      )}

      <Card title={t('m4.history')}>
        {history.data && history.data.length === 0 && <Empty>{t('common.none')}</Empty>}
        {history.data && history.data.length > 0 && (
          <div className="table-wrap">
            <table id="m4-history">
              <thead>
                <tr><th>{t('m4.date')}</th><th>{t('profile.province')}</th><th>{t('nav.weapons')}</th><th>{t('m4.status')}</th><th></th></tr>
              </thead>
              <tbody>
                {history.data.map((r) => (
                  <tr key={r.id}>
                    <td>{date(r.createdAt)}</td>
                    <td>{province(r.province)}<div className="cell-sub">{e('r', r.reason)}</div></td>
                    <td>{r.firstWeapon}<div className="cell-sub">{t('m4.weapons', { n: r.weaponCount })}</div></td>
                    <td>
                      <select value={r.status} onChange={async (ev) => {
                        await api(`/api/model4/requests/${r.id}/status`, { method: 'PATCH', body: { status: ev.target.value } })
                        history.reload()
                      }}>
                        {['GENERATED', 'SUBMITTED', 'APPROVED', 'REFUSED'].map((s) => <option key={s} value={s}>{t(('m4.status.' + s) as TKey)}</option>)}
                      </select>
                    </td>
                    <td className="actions">
                      <button className="btn sm" onClick={() => downloadFile(`/api/model4/requests/${r.id}/pdf`, 'model4.pdf', true)}>PDF</button>{' '}
                      <button className="btn sm ghost" onClick={() => restart(r.payload)}>{t('m4.reuse')}</button>{' '}
                      <button className="btn sm ghost" onClick={async () => {
                        if (!confirm(t('common.confirmDelete'))) return
                        await api(`/api/model4/requests/${r.id}`, { method: 'DELETE' })
                        history.reload()
                      }}>×</button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>
    </Page>
  )
}

export function WeaponEditor({ index, item, inventory, onChange, onRemove }: {
  index: number; item: Model4WeaponItem; inventory: Weapon[]; onChange: (w: Model4WeaponItem) => void; onRemove?: () => void
}) {
  const { t, e } = useI18n()
  const [mode, setMode] = useState<'new' | 'inventory'>(item.weaponId ? 'inventory' : 'new')
  const set = (patch: Partial<Model4WeaponItem>) => onChange({ ...item, ...patch })
  const candidates = inventory.filter((w) => w.status !== 'DISPOSED')
  const pick = (id: string) => {
    const w = inventory.find((x) => String(x.id) === id)
    if (!w) return onChange(emptyWeapon())
    onChange({
      weaponId: w.id, category: w.category, actionType: w.actionType, make: w.make, model: w.model, calibre: w.calibre,
      serialNumber: w.serialNumber, capacity: w.capacity, barrelLengthMm: w.barrelLengthMm, totalLengthMm: w.totalLengthMm, saveToInventory: false,
    })
  }
  const str = (k: keyof Model4WeaponItem) => ({ value: (item[k] as string | null | undefined) ?? '', onChange: (ev: React.ChangeEvent<HTMLInputElement>) => set({ [k]: ev.target.value }) })
  const num = (k: 'capacity' | 'barrelLengthMm' | 'totalLengthMm') => ({ type: 'number', min: 0, value: item[k] ?? '', onChange: (ev: React.ChangeEvent<HTMLInputElement>) => set({ [k]: numOrNull(ev.target.value) }) })

  return (
    <div className="weapon-block">
      <div className="row" style={{ marginBottom: 12 }}>
        <h3>{t('m4.weaponN', { n: index + 1 })}</h3>
        <span className="spacer" />
        {candidates.length > 0 && (
          <div className="lang-switch" style={{ color: 'var(--ink-2)', borderColor: 'var(--line-2)' }}>
            <button className={mode === 'new' ? 'active' : ''} onClick={() => { setMode('new'); onChange(emptyWeapon()) }}>{t('m4.newWeapon')}</button>
            <button className={mode === 'inventory' ? 'active' : ''} onClick={() => setMode('inventory')}>{t('m4.fromInventory')}</button>
          </div>
        )}
        {onRemove && <button className="btn sm ghost" onClick={onRemove}>{t('m4.removeWeapon')}</button>}
      </div>
      {mode === 'inventory' && (
        <Field label={t('m4.fromInventory')}>
          <select value={item.weaponId ?? ''} onChange={(ev) => pick(ev.target.value)}>
            <option value="">—</option>
            {candidates.map((w) => <option key={w.id} value={w.id}>{w.make} {w.model} {w.calibre ? `· ${w.calibre}` : ''} {w.serialNumber ? `· ${w.serialNumber}` : ''}</option>)}
          </select>
        </Field>
      )}
      {(mode === 'new' || item.weaponId) && (
        <div className="form-grid" style={{ marginTop: mode === 'inventory' ? 12 : 0 }}>
          <Field label={t('weapon.category')}>
            <select value={item.category} onChange={(ev) => set({ category: ev.target.value as Weapon['category'] })}>
              {WEAPON_CATEGORIES.map((c) => <option key={c} value={c}>{e('cat', c)}</option>)}
            </select>
          </Field>
          <Field label={t('weapon.action')}>
            <select value={item.actionType ?? ''} onChange={(ev) => set({ actionType: (ev.target.value || null) as Weapon['actionType'] })}>
              <option value="">—</option>
              {ACTION_TYPES.map((c) => <option key={c} value={c}>{e('act', c)}</option>)}
            </select>
          </Field>
          <Field id={`w${index}-make`} label={t('weapon.make')}><input {...str('make')} required /></Field>
          <Field id={`w${index}-model`} label={t('weapon.model')}><input {...str('model')} /></Field>
          <Field id={`w${index}-calibre`} label={t('weapon.calibre')}><input {...str('calibre')} /></Field>
          <Field label={t('weapon.serial')} hint={t('common.optional')}><input {...str('serialNumber')} /></Field>
          <Field label={t('weapon.capacity')}><input {...num('capacity')} /></Field>
          <Field label={t('weapon.barrel')}><input {...num('barrelLengthMm')} /></Field>
          {mode === 'new' && (
            <div className="field wide">
              <Check checked={!!item.saveToInventory} onChange={(v) => set({ saveToInventory: v })}>{t('m4.saveToInventory')}</Check>
            </div>
          )}
        </div>
      )}
    </div>
  )
}
