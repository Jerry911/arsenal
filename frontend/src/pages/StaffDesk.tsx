import { useEffect, useState } from 'react'
import { api, downloadFile, type Member, type Visit } from '../api'
import { Badge, Card, Empty, ErrorText, Field, Page, useLoad } from '../components/ui'
import { useI18n } from '../i18n'

const today = () => new Date().toISOString().slice(0, 10)

export default function StaffDesk() {
  const { t, e, date, dateTime } = useI18n()
  const present = useLoad(() => api<Visit[]>('/api/range/staff/present'))
  const [q, setQ] = useState('')
  const [members, setMembers] = useState<Member[] | null>(null)
  const [error, setError] = useState<unknown>(null)
  const [lanes, setLanes] = useState<Record<number, string>>({})
  const [from, setFrom] = useState(today().slice(0, 8) + '01')
  const [to, setTo] = useState(today())

  const search = async (query: string) => {
    try {
      setMembers(await api<Member[]>('/api/range/staff/members?q=' + encodeURIComponent(query)))
    } catch (err) {
      setError(err)
    }
  }

  useEffect(() => {
    const h = setTimeout(() => search(q), 250)
    return () => clearTimeout(h)
  }, [q])

  // refresh the "present" list every 30 s
  useEffect(() => {
    const h = setInterval(present.reload, 30_000)
    return () => clearInterval(h)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  const act = async (path: string, body?: unknown) => {
    setError(null)
    try {
      await api(path, { method: 'POST', body })
      present.reload()
      search(q)
    } catch (err) {
      setError(err)
    }
  }

  const address = (m: Member) => [[m.street, m.houseNumber, m.box && `bus ${m.box}`].filter(Boolean).join(' '), [m.postalCode, m.city].filter(Boolean).join(' ')].filter(Boolean).join(', ')

  return (
    <Page title={t('staff.title')}>
      <ErrorText error={error} />
      <div className="grid-2" style={{ alignItems: 'start' }}>
        <Card title={t('staff.present', { n: present.data?.length ?? 0 })}>
          {present.data && present.data.length === 0 && <Empty>{t('staff.nobody')}</Empty>}
          <div className="present-list">
            {present.data?.map((v) => (
              <div className="present-item" id={'present-' + v.userId} key={v.id}>
                <span className="pulse" />
                <div className="grow">
                  <div className="cell-title">{v.firstName} {v.lastName} {v.lane && <span className="lane-tag">{v.lane}</span>}</div>
                  <div className="cell-sub">{t('staff.since')} {dateTime(v.checkedInAt)} · {v.licenceSummary}</div>
                </div>
                <button id={'present-checkout-' + v.userId} className="btn sm" onClick={() => act(`/api/range/staff/visits/${v.id}/check-out`)}>{t('range.checkOut')}</button>
              </div>
            ))}
          </div>
        </Card>
        <Card title={t('staff.register')}>
          <div className="row" style={{ alignItems: 'flex-end' }}>
            <Field label={t('staff.from')}><input type="date" value={from} onChange={(ev) => setFrom(ev.target.value)} /></Field>
            <Field label={t('staff.to')}><input type="date" value={to} onChange={(ev) => setTo(ev.target.value)} /></Field>
            <button className="btn" onClick={() => downloadFile(`/api/range/staff/register.csv?from=${from}&to=${to}`, 'schietregister.csv')}>{t('staff.exportCsv')}</button>
          </div>
        </Card>
      </div>
      <Card title={t('staff.find')} actions={<input id="staff-search" placeholder={t('common.search')} value={q} onChange={(ev) => setQ(ev.target.value)} style={{ maxWidth: 280 }} autoFocus />}>
        <p className="muted small">{t('staff.membersInfo')}</p>
        {members && members.length === 0 && <Empty>{t('common.none')}</Empty>}
        {members && members.length > 0 && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr><th>{t('auth.lastName')}</th><th>{t('profile.contact')}</th><th>{t('nav.licences')}</th><th>{t('staff.lastVisit')}</th><th></th></tr>
              </thead>
              <tbody>
                {members.map((m) => (
                  <tr key={m.id} id={'member-' + m.id}>
                    <td>
                      <div className="cell-title">{m.lastName} {m.firstName}</div>
                      <div className="cell-sub">{date(m.birthDate)}{m.birthDate && address(m) ? ' · ' : ''}{address(m)}</div>
                    </td>
                    <td>
                      <a href={`mailto:${m.email}`}>{m.email}</a>
                      <div className="cell-sub">{[m.phone, m.mobile].filter(Boolean).join(' · ')}</div>
                    </td>
                    <td>
                      {m.validLicence ? <Badge tone="ok">{t('staff.validLicence')}</Badge> : <Badge tone="bad">{t('staff.noValidLicence')}</Badge>}
                      {m.licences.map((l, i) => (
                        <div key={i} className="cell-sub">{e('lt', l.type)} {l.number} {l.expiresOn && `→ ${date(l.expiresOn)}`}</div>
                      ))}
                    </td>
                    <td className="muted small">{dateTime(m.lastVisit)}</td>
                    <td className="actions">
                      {m.checkedIn ? (
                        <>
                          <Badge tone="ok">{t('staff.in')}</Badge>{' '}
                          <button className="btn sm" onClick={() => act(`/api/range/staff/members/${m.id}/check-out`)}>{t('range.checkOut')}</button>
                        </>
                      ) : (
                        <div className="row" style={{ justifyContent: 'flex-end', flexWrap: 'nowrap' }}>
                          <input placeholder={t('range.lane')} value={lanes[m.id] ?? ''} onChange={(ev) => setLanes({ ...lanes, [m.id]: ev.target.value })} style={{ width: 70, padding: '5px 8px' }} />
                          <button id={'member-checkin-' + m.id} className="btn sm primary" onClick={() => act(`/api/range/staff/members/${m.id}/check-in`, { lane: lanes[m.id] ?? '' })}>{t('range.checkIn')}</button>
                        </div>
                      )}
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
