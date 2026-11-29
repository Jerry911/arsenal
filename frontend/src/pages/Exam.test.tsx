import { fireEvent, screen, waitFor } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { byId, fail, mockApi, renderWithApp } from '../test/utils'
import Exam, { pick, type Question } from './Exam'

const questions: Question[] = [1, 2, 3, 4, 5].map((id) => ({ id, question: `Vraag ${id}?`, options: ['a', 'b', 'c'], answer: 1 }))
const bank = { id: 'test', title: 'Testlijst', federation: 'X', language: 'nl', year: 2026, questionCount: 5, source: 'Test',
  exam: { questions: 2, minutes: 20, passMark: 2 }, questions }

describe('pick', () => {
  it('shows every question once before repeating', () => {
    const seen = new Set<number>()
    for (let round = 0; round < 2; round++) pick({ id: 'p', questions }, 2).forEach((q) => seen.add(q.id))
    expect(seen.size).toBe(4)
    const third = pick({ id: 'p', questions }, 2)
    expect(third.map((q) => q.id)).toContain(questions.find((q) => !seen.has(q.id))!.id)
    expect(new Set(third.map((q) => q.id)).size).toBe(2)
  })
})

describe('Exam page', () => {
  function setup() {
    mockApi({
      'GET /api/auth/me': fail(401, 'unauthorized'),
      'GET /api/public/exam/banks': [bank],
      'GET /api/public/exam/banks/test': bank,
    })
    renderWithApp(<Exam />, '/exam')
  }

  it('practice mode gives feedback per question', async () => {
    setup()
    await waitFor(() => expect(byId('exam-start')).toBeEnabled())
    fireEvent.click(byId('exam-mode-practice'))
    fireEvent.click(byId('exam-start'))
    expect(byId('exam-question')).toHaveTextContent(/Vraag \d\?/)
    fireEvent.click(byId('exam-option-0'))
    fireEvent.click(byId('exam-check'))
    expect(byId('exam-feedback-wrong')).toHaveTextContent('B. b')
    fireEvent.click(byId('exam-next'))
    fireEvent.click(byId('exam-option-1'))
    fireEvent.click(byId('exam-check'))
    expect(byId('exam-feedback-correct')).toBeInTheDocument()
    fireEvent.click(byId('exam-next'))
    expect(byId('exam-result')).toHaveTextContent('Resultaat: 1/2')
    expect(screen.getByText('Niet geslaagd. Blijven oefenen!')).toBeInTheDocument()
  })

  it('exam mode scores at the end', async () => {
    setup()
    await waitFor(() => expect(byId('exam-start')).toBeEnabled())
    fireEvent.click(byId('exam-start'))
    expect(screen.getByText(/Nog \d+:\d\d/)).toBeInTheDocument()
    for (let i = 0; i < 2; i++) {
      fireEvent.click(byId('exam-option-1'))
      fireEvent.click(byId('exam-next'))
    }
    expect(byId('exam-result')).toHaveTextContent('Resultaat: 2/2')
    expect(screen.getByText('Geslaagd!')).toBeInTheDocument()
  })
})
