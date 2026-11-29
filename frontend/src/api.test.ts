import { describe, expect, it, vi } from 'vitest'
import { api, ApiError, setUnauthorizedHandler } from './api'
import { fail, mockApi } from './test/utils'

describe('api client', () => {
  it('sends the CSRF token from the cookie on writes, as JSON', async () => {
    const calls = mockApi({ 'POST /api/weapons': { id: 7 } })
    const fetchSpy = vi.mocked(fetch)
    const result = await api<{ id: number }>('/api/weapons', { method: 'POST', body: { make: 'CZ' } })
    expect(result.id).toBe(7)
    expect(calls.map((c) => c.path)).toEqual(['/api/auth/csrf', '/api/weapons'])
    const init = fetchSpy.mock.calls[1][1] as RequestInit
    expect((init.headers as Record<string, string>)['X-XSRF-TOKEN']).toBe('test-token')
    expect((init.headers as Record<string, string>)['Content-Type']).toBe('application/json')
    expect(calls[1].body).toEqual({ make: 'CZ' })
  })

  it('does not fetch a CSRF token for reads', async () => {
    const calls = mockApi({ 'GET /api/weapons': [] })
    await api('/api/weapons')
    expect(calls.map((c) => c.path)).toEqual(['/api/weapons'])
  })

  it('turns error responses into ApiError with the backend code', async () => {
    mockApi({ 'POST /api/auth/login': fail(401, 'bad_credentials') })
    const err = (await api('/api/auth/login', { method: 'POST', body: {} }).catch((e: unknown) => e as ApiError)) as ApiError
    expect(err).toBeInstanceOf(ApiError)
    expect(err.status).toBe(401)
    expect(err.code).toBe('bad_credentials')
  })

  it('reports an expired session, but not for login attempts', async () => {
    const handler = vi.fn()
    setUnauthorizedHandler(handler)
    mockApi({ 'GET /api/weapons': fail(401, 'unauthorized'), 'POST /api/auth/login': fail(401, 'bad_credentials') })
    await api('/api/weapons').catch(() => {})
    expect(handler).toHaveBeenCalledTimes(1)
    await api('/api/auth/login', { method: 'POST', body: {} }).catch(() => {})
    expect(handler).toHaveBeenCalledTimes(1)
  })

  it('handles empty responses', async () => {
    mockApi({ 'DELETE /api/weapons/1': null })
    await expect(api('/api/weapons/1', { method: 'DELETE' })).resolves.toBeUndefined()
  })
})
