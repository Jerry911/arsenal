import { fireEvent, screen, waitFor } from '@testing-library/react'
import { Route, Routes } from 'react-router'
import { describe, expect, it } from 'vitest'
import { byId, fail, INFO, mockApi, renderWithApp, USER } from '../test/utils'
import { Login, Register } from './Auth'

const loginPage = (
  <Routes>
    <Route path="/login" element={<Login />} />
    <Route path="/" element={<div id="home">home</div>} />
  </Routes>
)

describe('Login', () => {
  it('logs in and goes to the dashboard', async () => {
    const calls = mockApi({ 'GET /api/auth/me': fail(401, 'unauthorized'), 'POST /api/auth/login': USER })
    renderWithApp(loginPage, '/login')
    await waitFor(() => expect(byId('login-email')).toBeInTheDocument())
    fireEvent.change(byId('login-email'), { target: { value: 'ton@example.be' } })
    fireEvent.change(byId('login-password'), { target: { value: 'Geheim12345' } })
    fireEvent.click(byId('login-submit'))
    await waitFor(() => expect(byId('home')).toBeInTheDocument())
    expect(calls.find((c) => c.path === '/api/auth/login')?.body).toEqual({ email: 'ton@example.be', password: 'Geheim12345' })
  })

  it('shows a translated error on wrong credentials', async () => {
    mockApi({ 'GET /api/auth/me': fail(401, 'unauthorized'), 'POST /api/auth/login': fail(401, 'bad_credentials') })
    renderWithApp(loginPage, '/login')
    await waitFor(() => expect(byId('login-email')).toBeInTheDocument())
    fireEvent.change(byId('login-email'), { target: { value: 'x@y.be' } })
    fireEvent.change(byId('login-password'), { target: { value: 'fout' } })
    fireEvent.click(byId('login-submit'))
    expect(await screen.findByRole('alert')).toHaveTextContent('Verkeerd e-mailadres of wachtwoord.')
  })

  it('tells that Arsenal is free', async () => {
    mockApi({ 'GET /api/auth/me': fail(401, 'unauthorized') })
    renderWithApp(loginPage, '/login')
    expect(await screen.findByText(/Geen licentiesleutel, geen abonnement/)).toBeInTheDocument()
  })

  it('hides the register link when registration is closed', async () => {
    mockApi({ 'GET /api/auth/me': fail(401, 'unauthorized'), 'GET /api/public/info': { ...INFO, registrationOpen: false } })
    renderWithApp(loginPage, '/login')
    await waitFor(() => expect(byId('login-email')).toBeInTheDocument())
    expect(byId('link-register')).toBeNull()
  })
})

describe('Register', () => {
  it('needs the privacy consent, and in range mode the range consent', async () => {
    const calls = mockApi({
      'GET /api/auth/me': fail(401, 'unauthorized'),
      'GET /api/public/info': { ...INFO, rangeMode: true, rangeName: 'De Roos' },
      'POST /api/auth/register': USER,
    })
    renderWithApp(<Routes><Route path="/register" element={<Register />} /><Route path="/profile" element={<div id="profile" />} /></Routes>, '/register')
    await waitFor(() => expect(byId('register-email')).toBeInTheDocument())
    fireEvent.change(byId('register-firstname'), { target: { value: 'Ton' } })
    fireEvent.change(byId('register-lastname'), { target: { value: 'Kuypers' } })
    fireEvent.change(byId('register-email'), { target: { value: 'ton@example.be' } })
    fireEvent.change(byId('register-password'), { target: { value: 'Geheim12345' } })
    expect(byId('register-submit')).toBeDisabled()
    fireEvent.click(byId('register-privacy'))
    expect(byId('register-submit')).toBeDisabled()
    expect(screen.getByText(/De Roos mijn contactgegevens/)).toBeInTheDocument()
    fireEvent.click(byId('register-range'))
    expect(byId('register-submit')).toBeEnabled()
    fireEvent.click(byId('register-submit'))
    await waitFor(() => expect(byId('profile')).toBeInTheDocument())
    expect(calls.find((c) => c.path === '/api/auth/register')?.body).toMatchObject({
      email: 'ton@example.be', acceptPrivacy: true, acceptRangeSharing: true, language: 'nl',
    })
  })
})
