import { waitFor } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { byId, mockApi, renderWithApp } from '../test/utils'
import LogPage from './Log'

const summary = { licenceNumber: 'VSL-1', categories: 'B', periodStart: '2026-03-01', periodEnd: '2027-02-28', validSessions: 9,
  requiredSessions: 12, quarters: 3, requiredQuarters: 2, ok: false, unsigned: 1, perCategory: { B: 9 },
  renewalFrom: '2027-01-01', renewalUntil: '2027-02-01', anniversaryKnown: true }

describe('Shooting log', () => {
  function routes(s: object) {
    return { 'GET /api/log/summary': s, 'GET /api/log': [], 'GET /api/weapons': [], 'GET /api/ammo': [] }
  }
  it('shows progress and what is missing', async () => {
    mockApi(routes(summary))
    renderWithApp(<LogPage />)
    await waitFor(() => expect(byId('log-valid')).toHaveTextContent('9 / 12'))
    expect(byId('log-quarters')).toHaveTextContent('3 / 2')
    expect(byId('log-not-ok')).toHaveTextContent('Nog 3 schietbeurt(en) nodig.')
    expect(document.body).toHaveTextContent('1 schietbeurt(en) nog niet afgetekend')
    expect(document.body).toHaveTextContent('Verlenging aanvragen tussen 1/1/2027 en 1/2/2027.')
  })
  it('confirms when the requirements are met', async () => {
    mockApi(routes({ ...summary, validSessions: 12, ok: true, unsigned: 0 }))
    renderWithApp(<LogPage />)
    await waitFor(() => expect(byId('log-ok')).toBeInTheDocument())
  })
})
