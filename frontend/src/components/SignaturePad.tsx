import { useEffect, useRef, useState } from 'react'
import { useI18n } from '../i18n'

/** Draw a signature with mouse, finger or pen; returns a PNG data URL with a transparent background. */
export function SignaturePad({ existingUrl, onSave }: { existingUrl?: string | null; onSave: (dataUrl: string | null) => Promise<void> | void }) {
  const { t } = useI18n()
  const canvas = useRef<HTMLCanvasElement>(null)
  const drawing = useRef(false)
  const [dirty, setDirty] = useState(false)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    const c = canvas.current
    if (!c) return
    const ratio = window.devicePixelRatio || 1
    c.width = c.offsetWidth * ratio
    c.height = c.offsetHeight * ratio
    const ctx = c.getContext('2d')!
    ctx.scale(ratio, ratio)
    ctx.lineWidth = 2.2
    ctx.lineCap = 'round'
    ctx.lineJoin = 'round'
    ctx.strokeStyle = '#10213a'
    if (existingUrl) {
      const img = new Image()
      img.onload = () => ctx.drawImage(img, 0, 0, c.offsetWidth, c.offsetHeight)
      img.src = existingUrl
    }
  }, [existingUrl])

  const pos = (e: React.PointerEvent) => {
    const r = canvas.current!.getBoundingClientRect()
    return { x: e.clientX - r.left, y: e.clientY - r.top }
  }
  const down = (e: React.PointerEvent) => {
    drawing.current = true
    canvas.current!.setPointerCapture(e.pointerId)
    const ctx = canvas.current!.getContext('2d')!
    const p = pos(e)
    ctx.beginPath()
    ctx.moveTo(p.x, p.y)
  }
  const move = (e: React.PointerEvent) => {
    if (!drawing.current) return
    const ctx = canvas.current!.getContext('2d')!
    const p = pos(e)
    ctx.lineTo(p.x, p.y)
    ctx.stroke()
    setDirty(true)
  }
  const up = () => {
    drawing.current = false
  }
  const clear = () => {
    const c = canvas.current!
    c.getContext('2d')!.clearRect(0, 0, c.width, c.height)
    setDirty(true)
  }
  const save = async () => {
    setBusy(true)
    try {
      const c = canvas.current!
      const blank = !c.getContext('2d')!.getImageData(0, 0, c.width, c.height).data.some((v, i) => i % 4 === 3 && v > 0)
      await onSave(blank ? null : c.toDataURL('image/png'))
      setDirty(false)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="signature">
      <p className="muted small">{t('hh.signHere')}</p>
      <canvas ref={canvas} className="signature-pad" onPointerDown={down} onPointerMove={move} onPointerUp={up} onPointerLeave={up} />
      <div className="row" style={{ marginTop: 8 }}>
        <button className="btn sm ghost" onClick={clear}>{t('hh.clear')}</button>
        <span className="spacer" />
        <button className="btn sm primary" onClick={save} disabled={!dirty || busy}>{t('hh.saveSignature')}</button>
      </div>
    </div>
  )
}
