import { render } from '@testing-library/react'
import type { ReactElement } from 'react'
import { MemoryRouter } from 'react-router'
import { vi } from 'vitest'
import { AuthProvider } from '../auth'
import { I18nProvider } from '../i18n'

export interface Call { method: string; path: string; body: unknown }

type Handler = unknown | ((body: unknown, call: Call) => unknown)
export type Routes = Record<string, Handler>

/** Error response: return this from a route to make the API fail. */
export function fail(status: number, error: string) {
  return { __status: status, error, message: error }
}

export const INFO = {
  name: 'Arsenal', version: 'test', setupRequired: false, rangeMode: false, registrationOpen: true,
  dataRetentionMonths: 60, mailEnabled: false, noticeboardEnabled: true,
}

export const USER = { id: 1, email: 'ton@example.be', firstName: 'Ton', lastName: 'Kuypers', role: 'USER', language: 'nl', privacyAccepted: true, rangeSharingAccepted: true }

/**
 * Replaces fetch with a fake backend. Routes are "METHOD /path" (without query string).
 * Returns the list of calls so tests can check what was sent.
 */
export function mockApi(routes: Routes) {
  const calls: Call[] = []
  const all: Routes = {
    'GET /api/auth/csrf': {},
    'GET /api/public/info': INFO,
    'GET /api/auth/me': USER,
    'GET /api/notifications': { unreadMessages: 0, newWishMatches: 0 },
    ...routes,
  }
  const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = new URL(String(input), 'http://localhost')
    const method = (init?.method ?? 'GET').toUpperCase()
    const key = `${method} ${url.pathname}`
    let body: unknown = undefined
    if (typeof init?.body === 'string') body = JSON.parse(init.body)
    else if (init?.body instanceof FormData) body = init.body
    const call = { method, path: url.pathname + url.search, body }
    calls.push(call)
    if (key === 'GET /api/auth/csrf') document.cookie = 'XSRF-TOKEN=test-token; path=/'
    if (!(key in all)) return new Response(JSON.stringify({ error: 'not_found' }), { status: 404, headers: { 'Content-Type': 'application/json' } })
    const h = all[key]
    const result = typeof h === 'function' ? (h as (b: unknown, c: Call) => unknown)(body, call) : h
    const status = (result as { __status?: number })?.__status ?? 200
    if (result === undefined || result === null) return new Response(null, { status: 204 })
    return new Response(JSON.stringify(result), { status, headers: { 'Content-Type': 'application/json' } })
  })
  vi.stubGlobal('fetch', fetchMock)
  return calls
}

/** Renders a page inside the app providers (router, i18n, auth). */
export function renderWithApp(ui: ReactElement, route = '/') {
  window.localStorage.setItem('arsenal.lang', 'nl')
  return render(
    <MemoryRouter initialEntries={[route]}>
      <I18nProvider>
        <AuthProvider>{ui}</AuthProvider>
      </I18nProvider>
    </MemoryRouter>,
  )
}

export const byId = <T extends HTMLElement = HTMLElement>(id: string) => document.getElementById(id) as T
