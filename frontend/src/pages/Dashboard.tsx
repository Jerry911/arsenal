import { Link } from 'react-router'
import { api, type Licence } from '../api'
import { useAuth } from '../auth'
import { Alert, Badge, Card, Page, useLoad } from '../components/ui'
import { useI18n } from '../i18n'

interface Dash {
  weaponsOwned: number
  weaponsApplied: number
  licences: number
  attention: Licence[]
  missingForModel4: string[]
}

export function LicenceState({ l }: { l: Licence }) {
  const { t } = useI18n()
  if (!l.state) return null
  const tone = l.state === 'VALID' ? 'ok' : l.state === 'EXPIRING' ? 'warn' : 'bad'
  return <Badge tone={tone}>{t(('licence.state.' + l.state) as 'licence.state.VALID')}</Badge>
}

export function daysText(t: ReturnType<typeof useI18n>['t'], l: Licence) {
  if (l.daysLeft == null) return t('licence.noExpiry')
  return l.daysLeft < 0 ? t('licence.expiredAgo', { n: -l.daysLeft }) : t('licence.daysLeft', { n: l.daysLeft })
}

export default function Dashboard() {
  const { t, e, date } = useI18n()
  const { user } = useAuth()
  const { data } = useLoad(() => api<Dash>('/api/dashboard'))

  return (
    <Page title={t('dash.hello', { name: user?.firstName ?? '' })} actions={<Link id="dashboard-new-model4" className="btn brass" to="/model4">{t('dash.newModel4')}</Link>}>
      {data && data.missingForModel4.length > 0 && (
        <Alert tone="info">
          <div className="row">
            <span>{t('dash.profileIncomplete', { fields: data.missingForModel4.map((f) => e('field', f)).join(', ') })}</span>
            <span className="spacer" />
            <Link className="btn sm" to="/profile">{t('dash.completeProfile')}</Link>
          </div>
        </Alert>
      )}
      <div className="grid-3">
        <Card className="stat accent"><div id="stat-owned" className="value">{data?.weaponsOwned ?? '–'}</div><div className="label">{t('dash.owned')}</div></Card>
        <Card className="stat"><div className="value">{data?.weaponsApplied ?? '–'}</div><div className="label">{t('dash.applied')}</div></Card>
        <Card className="stat"><div id="stat-licences" className="value">{data?.licences ?? '–'}</div><div className="label">{t('dash.licences')}</div></Card>
      </div>
      <Card title={t('dash.attention')} actions={<Link to="/licences" className="btn sm ghost">{t('nav.licences')} →</Link>}>
        {data && data.attention.length === 0 && <p className="muted">{t('dash.allGood')}</p>}
        {data && data.attention.length > 0 && (
          <div className="table-wrap">
            <table>
              <tbody>
                {data.attention.map((l) => (
                  <tr key={l.id}>
                    <td><div className="cell-title">{e('lt', l.type)}</div><div className="cell-sub">{l.number}</div></td>
                    <td>{date(l.expiresOn)}</td>
                    <td className="muted">{daysText(t, l)}</td>
                    <td className="actions"><LicenceState l={l} /></td>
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
