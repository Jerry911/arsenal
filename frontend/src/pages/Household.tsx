import { useState } from 'react'
import { api, type HouseholdMember } from '../api'
import { SignaturePad } from '../components/SignaturePad'
import { Badge, Card, clean, Empty, ErrorText, Field, Modal, Page, useLoad } from '../components/ui'
import { useI18n } from '../i18n'

export default function Household() {
  const { t, date } = useI18n()
  const { data, reload } = useLoad(() => api<HouseholdMember[]>('/api/household'))
  const [editing, setEditing] = useState<HouseholdMember | null>(null)
  const [sigVersion, setSigVersion] = useState(0)
  const mySig = useLoad(async () => {
    const res = await api<Response>('/api/me/signature', { raw: true })
    return res.status === 204 ? null : URL.createObjectURL(await res.blob())
  }, [sigVersion])

  const saveMine = async (dataUrl: string | null) => {
    await api('/api/me/signature', { method: 'PUT', body: { dataUrl } })
    setSigVersion((v) => v + 1)
  }

  return (
    <Page title={t('hh.title')} intro={t('hh.intro')}>
      <Card title={t('hh.mySignature')}>
        <p className="muted small">{t('hh.mySignatureHint')}</p>
        {mySig.data !== undefined && <SignaturePad id="my-signature" key={sigVersion} existingUrl={mySig.data} onSave={saveMine} />}
      </Card>
      <Card title={t('hh.members')} actions={<button id="household-add" className="btn primary" onClick={() => setEditing({ firstName: '', lastName: '' })}>+ {t('hh.add')}</button>}>
        {data && data.length === 0 && <Empty>{t('hh.empty')}</Empty>}
        {data && data.length > 0 && (
          <div className="table-wrap">
            <table>
              <tbody>
                {data.map((m) => (
                  <tr key={m.id} className="clickable" onClick={() => setEditing(m)}>
                    <td><div className="cell-title">{m.firstName} {m.lastName}</div><div className="cell-sub">{m.relationship}</div></td>
                    <td>{date(m.birthDate)} {!m.adult && <Badge tone="info">{t('hh.minor')}</Badge>}</td>
                    <td className="actions">{m.hasSignature ? <img className="sig-preview" src={`/api/household/${m.id}/signature?v=${sigVersion}`} alt="" /> : <Badge tone="neutral">{t('hh.noSignature')}</Badge>}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>
      {editing && <MemberForm member={editing} onClose={() => { setEditing(null); setSigVersion((v) => v + 1); reload() }} />}
    </Page>
  )
}

function MemberForm({ member, onClose }: { member: HouseholdMember; onClose: () => void }) {
  const { t } = useI18n()
  const [m, setM] = useState<HouseholdMember>(member)
  const [error, setError] = useState<unknown>(null)
  const str = (k: keyof HouseholdMember) => ({ value: (m[k] as string | null | undefined) ?? '', onChange: (e: React.ChangeEvent<HTMLInputElement>) => setM({ ...m, [k]: e.target.value }) })
  const save = async () => {
    try {
      const body = clean({ ...m, hasSignature: undefined, adult: undefined })
      const r = m.id ? await api<HouseholdMember>(`/api/household/${m.id}`, { method: 'PUT', body }) : await api<HouseholdMember>('/api/household', { method: 'POST', body })
      setM(r)
      if (member.id) onClose()
    } catch (err) {
      setError(err)
    }
  }
  const remove = async () => {
    if (m.id && confirm(t('common.confirmDelete'))) {
      await api(`/api/household/${m.id}`, { method: 'DELETE' })
      onClose()
    }
  }
  const saveSig = async (dataUrl: string | null) => {
    setM(await api<HouseholdMember>(`/api/household/${m.id}/signature`, { method: 'PUT', body: { dataUrl } }))
  }
  return (
    <Modal title={m.id ? t('hh.edit') : t('hh.add')} onClose={onClose} footer={
      <>{m.id && <button className="btn danger" onClick={remove}>{t('common.delete')}</button>}<span className="spacer" />
        <button className="btn" onClick={onClose}>{t('common.close')}</button>
        <button id="member-save" className="btn primary" onClick={save} disabled={!m.firstName.trim() || !m.lastName.trim()}>{t('common.save')}</button></>
    }>
      <ErrorText error={error} />
      <div className="form-grid">
        <Field id="member-firstname" label={t('auth.firstName')}><input {...str('firstName')} /></Field>
        <Field id="member-lastname" label={t('auth.lastName')}><input {...str('lastName')} /></Field>
        <Field id="member-relationship" label={t('hh.relationship')}><input {...str('relationship')} /></Field>
        <Field id="member-birthdate" label={t('profile.birthDate')}><input type="date" {...str('birthDate')} /></Field>
        <Field label={t('profile.birthPlace')}><input {...str('birthPlace')} /></Field>
        <Field label={t('profile.nationalNumber')}><input {...str('nationalNumber')} className="mono" /></Field>
      </div>
      {m.id && (
        <div style={{ marginTop: 16 }}>
          <h3>{t('hh.sign')}</h3>
          <SignaturePad id="member-signature" existingUrl={m.hasSignature ? `/api/household/${m.id}/signature?t=${Date.now()}` : null} onSave={saveSig} />
        </div>
      )}
    </Modal>
  )
}
