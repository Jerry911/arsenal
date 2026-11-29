import { useState } from 'react'
import { api, type Licence, type Visit } from '../api'
import { useAuth } from '../auth'
import { Alert, Card, ErrorText, Field, Page, useLoad } from '../components/ui'
import { useI18n } from '../i18n'

interface MyStatus { rangeMode: boolean; consentGiven: boolean; current?: Visit; recent: Visit[] }

export default function RangePage() {
  const { t, dateTime } = useI18n()
  const { info, user, setUser } = useAuth()
  const { data, reload } = useLoad(() => api<MyStatus>('/api/range/me'))
  const licences = useLoad(() => api<Licence[]>('/api/licences'))
  const [lane, setLane] = useState('')
  const [error, setError] = useState<unknown>(null)

  const hasLicence = (licences.data ?? []).some((l) =>
    ['MODEL4', 'SPORT_SHOOTER_LICENCE', 'PROVISIONAL_SPORT_SHOOTER_LICENCE', 'HUNTING_PERMIT'].includes(l.type) && l.state !== 'EXPIRED')

  const act = async (path: string, body?: unknown) => {
    setError(null)
    try {
      await api(path, { method: 'POST', body })
      reload()
    } catch (err) {
      setError(err)
    }
  }

  const consent = async () => {
    await api('/api/me/range-consent', { method: 'POST', body: { accepted: true } })
    if (user) setUser({ ...user, rangeSharingAccepted: true })
    reload()
  }

  return (
    <Page title={info?.rangeName ?? t('range.title')} intro={info?.rangeAddress}>
      {data && !data.rangeMode && <Alert tone="info">{t('range.off')}</Alert>}
      {data && data.rangeMode && !data.consentGiven && (
        <Card title={t('consent.rangeTitle')}>
          <p>{t('consent.rangeText', { range: info?.rangeName ?? '' })}</p>
          <p className="muted small">{t('range.needConsent')}</p>
          <button id="range-consent" className="btn primary" onClick={consent}>{t('consent.accept')}</button>
        </Card>
      )}
      {data && data.rangeMode && data.consentGiven && (
        <Card>
          <div className="checkin-hero">
            <ErrorText error={error} />
            {data.current ? (
              <>
                <div id="range-status-in" className="status"><span className="pulse" />{t('range.checkedInSince', { time: dateTime(data.current.checkedInAt) })}
                  {data.current.lane && <> · {t('range.lane')} <span className="lane-tag">{data.current.lane}</span></>}</div>
                <button id="range-checkout" className="btn primary big" onClick={() => act('/api/range/check-out')}>{t('range.checkOut')}</button>
              </>
            ) : (
              <>
                <div className="status">{t('range.notCheckedIn')}</div>
                {!hasLicence && licences.data && <div style={{ maxWidth: 460, margin: '0 auto 16px' }}><Alert tone="warn">{t('range.noLicence')}</Alert></div>}
                <div className="row" style={{ justifyContent: 'center', alignItems: 'flex-end' }}>
                  <Field id="range-lane" label={t('range.lane') + ' (' + t('common.optional') + ')'}>
                    <input value={lane} onChange={(e) => setLane(e.target.value)} style={{ width: 120 }} />
                  </Field>
                  <button id="range-checkin" className="btn brass big" onClick={() => act('/api/range/check-in', { lane })}>{t('range.checkIn')}</button>
                </div>
              </>
            )}
          </div>
        </Card>
      )}
      {data && data.recent.length > 0 && (
        <Card title={t('range.recent')}>
          <div className="table-wrap">
            <table>
              <tbody>
                {data.recent.map((v) => (
                  <tr key={v.id}>
                    <td>{dateTime(v.checkedInAt)}</td>
                    <td>{v.checkedOutAt ? dateTime(v.checkedOutAt) : <span className="pulse" />}</td>
                    <td>{v.lane}</td>
                    <td className="muted small">{v.licenceSummary}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>
      )}
    </Page>
  )
}
