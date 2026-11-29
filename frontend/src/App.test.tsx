import { waitFor } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import App from './App'
import { byId, fail, INFO, mockApi, renderWithApp, USER } from './test/utils'

const dashboard = { weaponsOwned: 2, weaponsApplied: 1, licences: 3, attention: [], missingForModel4: [] }

describe('App', () => {
  it('sends a fresh installation to the setup page', async () => {
    mockApi({ 'GET /api/public/info': { ...INFO, setupRequired: true }, 'GET /api/auth/me': fail(401, 'unauthorized') })
    renderWithApp(<App />, '/weapons')
    await waitFor(() => expect(byId('setup-key')).toBeInTheDocument())
  })

  it('sends anonymous users to the login page', async () => {
    mockApi({ 'GET /api/auth/me': fail(401, 'unauthorized') })
    renderWithApp(<App />, '/weapons')
    await waitFor(() => expect(byId('login-email')).toBeInTheDocument())
  })

  it('shows the menu for the role and the mode', async () => {
    mockApi({ 'GET /api/dashboard': dashboard })
    renderWithApp(<App />, '/')
    await waitFor(() => expect(byId('stat-owned')).toHaveTextContent('2'))
    expect(byId('nav-weapons')).toBeInTheDocument()
    expect(byId('nav-board')).toBeInTheDocument()
    expect(byId('nav-range')).toBeNull()
    expect(byId('nav-admin-users')).toBeNull()
  })

  it('administrators of a range see everything', async () => {
    mockApi({ 'GET /api/dashboard': dashboard, 'GET /api/auth/me': { ...USER, role: 'ADMIN' },
      'GET /api/public/info': { ...INFO, rangeMode: true, noticeboardEnabled: false } })
    renderWithApp(<App />, '/')
    await waitFor(() => expect(byId('nav-admin-users')).toBeInTheDocument())
    expect(byId('nav-range')).toBeInTheDocument()
    expect(byId('nav-staff')).toBeInTheDocument()
    expect(byId('nav-board')).toBeNull()
  })

  it('asks for privacy consent when an administrator created the account', async () => {
    mockApi({ 'GET /api/dashboard': dashboard, 'GET /api/auth/me': { ...USER, privacyAccepted: false }, 'POST /api/me/privacy-consent': {} })
    renderWithApp(<App />, '/')
    await waitFor(() => expect(byId('privacy-accept')).toBeInTheDocument())
  })
})
