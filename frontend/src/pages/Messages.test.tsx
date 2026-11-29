import { fireEvent, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { byId, mockApi, renderWithApp } from '../test/utils'
import Messages from './Messages'

const first = { id: 1, listingId: 5, listingTitle: 'Glock 17 lader', senderId: 2, recipientId: 1, body: 'Nog beschikbaar?', createdAt: '2026-11-29T10:00:00Z', mine: false }
const reply = { ...first, id: 2, senderId: 1, recipientId: 2, body: 'Ja, kom kijken.', mine: true }

describe('Messages', () => {
  afterEach(() => {
    delete (Element.prototype as { scrollIntoView?: unknown }).scrollIntoView
  })

  it('sends a reply and keeps working when scrollIntoView returns a promise (current Chrome)', async () => {
    Element.prototype.scrollIntoView = vi.fn(() => Promise.resolve()) as unknown as Element['scrollIntoView']
    let thread = [first]
    const calls = mockApi({
      'GET /api/messages': [{ userId: 2, name: 'Josephus Peeters', lastMessage: 'Nog beschikbaar?', lastAt: first.createdAt, unread: 1, listingTitle: 'Glock 17 lader' }],
      'GET /api/messages/2': () => thread,
      'POST /api/messages': () => { thread = [first, reply]; return reply },
    })
    renderWithApp(<Messages />, '/messages?with=2')
    await waitFor(() => expect(byId('message-thread')).toHaveTextContent('Nog beschikbaar?'))

    fireEvent.change(byId('message-body'), { target: { value: 'Ja, kom kijken.' } })
    fireEvent.click(byId('message-send'))
    await waitFor(() => expect(byId('message-thread')).toHaveTextContent('Ja, kom kijken.'))
    expect(calls.find((c) => c.method === 'POST')?.body).toEqual({ recipientId: 2, listingId: 5, body: 'Ja, kom kijken.' })
    expect(byId('message-body')).toHaveValue('')
  })
})
