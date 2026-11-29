import { useEffect, useMemo, useState } from 'react'
import { api } from '../api'
import { Alert, Badge, Card, Field, Page, useLoad } from '../components/ui'
import { useI18n } from '../i18n'

interface BankInfo { id: string; title: string; federation: string; language: string; year: number; questionCount: number; exam: { questions: number; minutes: number; passMark: number }; source: string }
export interface Question { id: number; question: string; options: string[]; answer: number }
interface Bank extends BankInfo { questions: Question[] }

const LETTERS = ['A', 'B', 'C', 'D']

function storage(key: string, value?: number[]): number[] {
  try {
    if (value) window.localStorage.setItem(key, JSON.stringify(value))
    return JSON.parse(window.localStorage.getItem(key) ?? '[]')
  } catch {
    return []
  }
}

/** Picks n questions, unseen ones first; once all were seen, the cycle starts again. */
export function pick(bank: Pick<Bank, 'id' | 'questions'>, n: number): Question[] {
  const key = 'arsenal.exam.seen.' + bank.id
  let seen = new Set(storage(key))
  let unseen = bank.questions.filter((q) => !seen.has(q.id))
  const shuffle = <T,>(a: T[]) => a.map((x) => [Math.random(), x] as const).sort((p, q) => p[0] - q[0]).map((p) => p[1])
  let chosen = shuffle(unseen).slice(0, n)
  if (chosen.length < n) {
    seen = new Set()
    unseen = bank.questions.filter((q) => !chosen.includes(q))
    chosen = [...chosen, ...shuffle(unseen).slice(0, n - chosen.length)]
  }
  chosen.forEach((q) => seen.add(q.id))
  storage(key, [...seen])
  return chosen
}

export default function Exam() {
  const { t } = useI18n()
  const banks = useLoad(() => api<BankInfo[]>('/api/public/exam/banks'))
  const [bankId, setBankId] = useState('')
  const [mode, setMode] = useState<'exam' | 'practice'>('exam')
  const [bank, setBank] = useState<Bank | null>(null)
  const [questions, setQuestions] = useState<Question[] | null>(null)
  const [answers, setAnswers] = useState<(number | null)[]>([])
  const [i, setI] = useState(0)
  const [checked, setChecked] = useState(false)
  const [finished, setFinished] = useState(false)
  const [deadline, setDeadline] = useState(0)
  const [now, setNow] = useState(Date.now())
  const [seenCount, setSeenCount] = useState(0)

  useEffect(() => {
    if (!bankId && banks.data?.length) setBankId(banks.data[0].id)
  }, [banks.data, bankId])
  useEffect(() => {
    if (!bankId) return
    api<Bank>(`/api/public/exam/banks/${bankId}`).then((b) => { setBank(b); setSeenCount(storage('arsenal.exam.seen.' + b.id).length) })
  }, [bankId])
  useEffect(() => {
    if (!questions || finished || mode !== 'exam') return
    const h = setInterval(() => setNow(Date.now()), 1000)
    return () => clearInterval(h)
  }, [questions, finished, mode])

  const cfg = bank?.exam ?? { questions: 15, minutes: 20, passMark: 9 }
  const left = Math.max(0, deadline - now)
  useEffect(() => {
    if (questions && mode === 'exam' && !finished && deadline && left === 0) setFinished(true)
  }, [left, questions, mode, finished, deadline])

  const start = () => {
    if (!bank) return
    const q = pick(bank, cfg.questions)
    setQuestions(q)
    setAnswers(q.map(() => null))
    setI(0)
    setChecked(false)
    setFinished(false)
    setDeadline(Date.now() + cfg.minutes * 60_000)
    setNow(Date.now())
    setSeenCount(storage('arsenal.exam.seen.' + bank.id).length)
  }
  const score = useMemo(() => (questions ? questions.filter((q, k) => answers[k] === q.answer).length : 0), [questions, answers])

  const info = banks.data?.find((b) => b.id === bankId)

  if (!questions) {
    return (
      <Page title={t('exam.title')} intro={t('exam.intro')}>
        <Card>
          {banks.data && banks.data.length === 0 && <Alert tone="info">{t('exam.none')}</Alert>}
          {banks.data && banks.data.length > 0 && (
            <div className="stack">
              <Field label={t('exam.bank')}>
                <select id="exam-bank" value={bankId} onChange={(e) => setBankId(e.target.value)}>
                  {banks.data.map((b) => <option key={b.id} value={b.id}>{b.title} ({b.questionCount})</option>)}
                </select>
              </Field>
              <div className="choice-list">
                <label className={'choice' + (mode === 'exam' ? ' selected' : '')}><input id="exam-mode-exam" type="radio" checked={mode === 'exam'} onChange={() => setMode('exam')} /><span>{t('exam.modeExam')}</span></label>
                <label className={'choice' + (mode === 'practice' ? ' selected' : '')}><input id="exam-mode-practice" type="radio" checked={mode === 'practice'} onChange={() => setMode('practice')} /><span>{t('exam.modePractice')}</span></label>
              </div>
              {bank && (
                <div className="row small muted">
                  <span>{t('exam.seen', { seen: seenCount, total: bank.questions.length })}</span>
                  {seenCount > 0 && <button className="link" onClick={() => { storage('arsenal.exam.seen.' + bank.id, []); setSeenCount(0) }}>{t('exam.resetSeen')}</button>}
                </div>
              )}
              <div><button id="exam-start" className="btn brass big" disabled={!bank} onClick={start}>{t('exam.start')}</button></div>
              {info && <p className="muted small">{t('exam.source', { source: info.source })}</p>}
            </div>
          )}
        </Card>
      </Page>
    )
  }

  if (finished) {
    const passed = score >= cfg.passMark
    return (
      <Page title={t('exam.title')}>
        <Card>
          <div className="checkin-hero">
            <div id="exam-result" className="status"><strong>{t('exam.result', { score, total: questions.length })}</strong></div>
            <Alert tone={passed ? 'ok' : 'warn'}>{passed ? t('exam.passed') : t('exam.failed')}</Alert>
            {mode === 'exam' && left === 0 && <p className="muted small">{t('exam.timeUp')}</p>}
            <div style={{ marginTop: 16 }}><button id="exam-again" className="btn primary" onClick={() => setQuestions(null)}>{t('exam.again')}</button></div>
          </div>
        </Card>
        <Card title={t('exam.review')}>
          <div className="stack">
            {questions.map((q, k) => (
              <div key={q.id}>
                <div className="cell-title">{k + 1}. {q.question} {answers[k] === q.answer ? <Badge tone="ok">✓</Badge> : <Badge tone="bad">✗</Badge>}</div>
                {answers[k] != null && answers[k] !== q.answer && <div className="cell-sub" style={{ color: 'var(--bad)' }}>{LETTERS[answers[k]!]}. {q.options[answers[k]!]}</div>}
                <div className="cell-sub" style={{ color: 'var(--ok)' }}>{LETTERS[q.answer]}. {q.options[q.answer]}</div>
              </div>
            ))}
          </div>
        </Card>
      </Page>
    )
  }

  const q = questions[i]
  const chosen = answers[i]
  const mm = Math.floor(left / 60000)
  const ss = String(Math.floor((left % 60000) / 1000)).padStart(2, '0')
  const last = i === questions.length - 1
  const next = () => {
    setChecked(false)
    if (last) setFinished(true)
    else setI(i + 1)
  }

  return (
    <Page title={t('exam.title')}>
      <Card title={t('exam.question', { n: i + 1, total: questions.length })}
        actions={mode === 'exam' ? <span className="timer">{t('exam.timeLeft', { t: `${mm}:${ss}` })}</span> : <span className="muted small">{score} ✓</span>}>
        <div className={'progress'} style={{ marginBottom: 16 }}><div style={{ width: `${((i + 1) / questions.length) * 100}%` }} /></div>
        <div id="exam-question" className="exam-q">{q.question}</div>
        <div className="choice-list">
          {q.options.map((o, k) => {
            const cls = checked ? (k === q.answer ? ' correct' : k === chosen ? ' wrong' : '') : chosen === k ? ' selected' : ''
            return (
              <label key={k} className={'choice' + cls}>
                <input id={'exam-option-' + k} type="radio" checked={chosen === k} disabled={checked} onChange={() => setAnswers(answers.map((a, j) => (j === i ? k : a)))} />
                <span><strong>{LETTERS[k]}.</strong> {o}</span>
              </label>
            )
          })}
        </div>
        {checked && (
          <div style={{ marginTop: 12 }}>
            {chosen === q.answer ? <Alert id="exam-feedback-correct" tone="ok">{t('exam.correct')}</Alert> : <Alert id="exam-feedback-wrong" tone="bad">{t('exam.wrong', { a: `${LETTERS[q.answer]}. ${q.options[q.answer]}` })}</Alert>}
          </div>
        )}
        <div className="form-actions">
          {mode === 'exam' && i > 0 && <button id="exam-back" className="btn" onClick={() => setI(i - 1)}>{t('common.back')}</button>}
          {mode === 'practice' && !checked && <button id="exam-check" className="btn primary" disabled={chosen == null} onClick={() => setChecked(true)}>{t('exam.check')}</button>}
          {(mode === 'exam' || checked) && <button id="exam-next" className="btn primary" disabled={mode === 'exam' && chosen == null} onClick={next}>{last ? t('exam.finish') : t('exam.next')}</button>}
          {mode === 'exam' && <button id="exam-finish" className="btn ghost" onClick={() => setFinished(true)}>{t('exam.finish')}</button>}
        </div>
      </Card>
    </Page>
  )
}
