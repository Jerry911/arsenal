import { cloneElement, isValidElement, useEffect, useId, useState, type ReactNode } from 'react'
import { useI18n } from '../i18n'

export function Page({ title, actions, children, intro }: { title: string; actions?: ReactNode; children: ReactNode; intro?: ReactNode }) {
  return (
    <div className="page">
      <header className="page-head">
        <div>
          <h1>{title}</h1>
          {intro && <p className="muted intro">{intro}</p>}
        </div>
        {actions && <div className="page-actions">{actions}</div>}
      </header>
      {children}
    </div>
  )
}

export function Card({ title, children, actions, className }: { title?: ReactNode; children: ReactNode; actions?: ReactNode; className?: string }) {
  return (
    <section className={'card ' + (className ?? '')}>
      {(title || actions) && (
        <div className="card-head">
          {title && <h2>{title}</h2>}
          {actions}
        </div>
      )}
      {children}
    </section>
  )
}

export function Field({ label, hint, children, wide, error, id: fixedId }: { label: string; hint?: ReactNode; children: ReactNode; wide?: boolean; error?: string; id?: string }) {
  const autoId = useId()
  const id = fixedId ?? autoId
  const hintId = id + '-hint'
  const note = error ?? hint
  const control = isValidElement<{ id?: string; 'aria-describedby'?: string }>(children)
    ? cloneElement(children, { id: children.props.id ?? id, 'aria-describedby': note ? hintId : undefined })
    : children
  return (
    <div className={'field' + (wide ? ' wide' : '') + (error ? ' has-error' : '')}>
      <label className="label" htmlFor={id}>{label}</label>
      {control}
      {note && <span id={hintId} className={'hint' + (error ? ' error-text' : '')}>{note}</span>}
    </div>
  )
}

export function Check({ checked, onChange, children, id }: { checked: boolean; onChange: (v: boolean) => void; children: ReactNode; id?: string }) {
  return (
    <label className="check">
      <input id={id} type="checkbox" checked={checked} onChange={(e) => onChange(e.target.checked)} />
      <span>{children}</span>
    </label>
  )
}

export function Modal({ title, onClose, children, footer, wide, id }: { title: string; onClose: () => void; children: ReactNode; footer?: ReactNode; wide?: boolean; id?: string }) {
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && onClose()
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [onClose])
  return (
    <div className="modal-backdrop" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div id={id} className={'modal' + (wide ? ' wide' : '')} role="dialog" aria-modal="true" aria-label={title}>
        <div className="modal-head">
          <h2>{title}</h2>
          <button id="modal-close" className="icon-btn" onClick={onClose} aria-label="close">×</button>
        </div>
        <div className="modal-body">{children}</div>
        {footer && <div className="modal-foot">{footer}</div>}
      </div>
    </div>
  )
}

export function Badge({ tone = 'neutral', children }: { tone?: 'ok' | 'warn' | 'bad' | 'neutral' | 'info'; children: ReactNode }) {
  return <span className={'badge ' + tone}>{children}</span>
}

export function Alert({ tone = 'info', children, id }: { tone?: 'info' | 'warn' | 'bad' | 'ok'; children: ReactNode; id?: string }) {
  return <div id={id} role={tone === 'bad' ? 'alert' : undefined} className={'alert ' + tone}>{children}</div>
}

export function Empty({ children }: { children: ReactNode }) {
  return <div className="empty">{children}</div>
}

/** Small hook for "load once, reload on demand" data. */
export function useLoad<T>(loader: () => Promise<T>, deps: unknown[] = []) {
  const [data, setData] = useState<T | null>(null)
  const [error, setError] = useState<unknown>(null)
  const [tick, setTick] = useState(0)
  useEffect(() => {
    let alive = true
    loader().then(
      (d) => alive && (setData(d), setError(null)),
      (e) => alive && setError(e),
    )
    return () => {
      alive = false
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...deps, tick])
  return { data, error, reload: () => setTick((x) => x + 1), setData }
}

export function ErrorText({ error }: { error: unknown }) {
  const { error: msg } = useI18n()
  if (!error) return null
  return <Alert id="error" tone="bad">{msg(error)}</Alert>
}

/** Turns "" into null for optional fields before sending to the API. */
export function clean<T extends object>(o: T): T {
  const out: Record<string, unknown> = {}
  for (const [k, v] of Object.entries(o)) out[k] = v === '' ? null : v
  return out as T
}

export function numOrNull(v: string): number | null {
  if (v.trim() === '') return null
  const n = Number(v)
  return Number.isFinite(n) ? n : null
}
