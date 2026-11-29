import { useEffect, useRef, useState } from 'react'
import { useSearchParams } from 'react-router'
import { api, type Conversation, type Message } from '../api'
import { Card, Empty, ErrorText, Page, useLoad } from '../components/ui'
import { useI18n } from '../i18n'

export default function Messages() {
  const { t, dateTime } = useI18n()
  const [params, setParams] = useSearchParams()
  const convs = useLoad(() => api<Conversation[]>('/api/messages'))
  const active = params.get('with') ? Number(params.get('with')) : convs.data?.[0]?.userId ?? null
  const [thread, setThread] = useState<Message[]>([])
  const [body, setBody] = useState('')
  const [error, setError] = useState<unknown>(null)
  const end = useRef<HTMLDivElement>(null)

  useEffect(() => {
    if (active == null) return
    api<Message[]>(`/api/messages/${active}`).then((m) => { setThread(m); convs.reload() })
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [active])
  // block body: in current browsers scrollIntoView returns a Promise, which React would take for a cleanup function
  useEffect(() => {
    end.current?.scrollIntoView({ block: 'end' })
  }, [thread])

  const send = async () => {
    setError(null)
    try {
      const last = thread[thread.length - 1]
      await api('/api/messages', { method: 'POST', body: { recipientId: active, listingId: last?.listingId ?? null, body } })
      setBody('')
      setThread(await api<Message[]>(`/api/messages/${active}`))
      convs.reload()
    } catch (err) {
      setError(err)
    }
  }

  return (
    <Page title={t('msg.title')}>
      {convs.data && convs.data.length === 0 && <Empty>{t('msg.empty')}</Empty>}
      {convs.data && convs.data.length > 0 && (
        <div className="grid-2" style={{ gridTemplateColumns: 'minmax(220px, 1fr) 2fr', alignItems: 'start' }}>
          <Card>
            {convs.data.map((c) => (
              <div key={c.userId} id={'conversation-' + c.userId} className={'conv' + (c.userId === active ? ' active' : '')} onClick={() => setParams({ with: String(c.userId) })}>
                <div style={{ flex: 1, minWidth: 0 }}>
                  <div className="row"><strong>{c.name}</strong>{c.unread > 0 && <span className="nav-badge">{c.unread}</span>}</div>
                  {c.listingTitle && <div className="cell-sub">{t('msg.about', { title: c.listingTitle })}</div>}
                  <div className="cell-sub" style={{ whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>{c.lastMessage}</div>
                </div>
              </div>
            ))}
          </Card>
          <Card title={convs.data.find((c) => c.userId === active)?.name}>
            <div id="message-thread" className="thread">
              {thread.map((m) => (
                <div key={m.id} className={'bubble' + (m.mine ? ' mine' : '')}>
                  {m.listingTitle && <div className="meta">{t('msg.about', { title: m.listingTitle })}</div>}
                  {m.body}
                  <div className="meta">{dateTime(m.createdAt)}</div>
                </div>
              ))}
              <div ref={end} />
            </div>
            <ErrorText error={error} />
            <div className="row" style={{ marginTop: 12, alignItems: 'flex-end' }}>
              <textarea id="message-body" value={body} onChange={(e) => setBody(e.target.value)} placeholder={t('msg.write')} style={{ flex: 1, minHeight: 60 }}
                onKeyDown={(e) => { if (e.key === 'Enter' && (e.ctrlKey || e.metaKey) && body.trim()) send() }} />
              <button id="message-send" className="btn primary" disabled={!body.trim() || active == null} onClick={send}>{t('msg.send')}</button>
            </div>
          </Card>
        </div>
      )}
    </Page>
  )
}
