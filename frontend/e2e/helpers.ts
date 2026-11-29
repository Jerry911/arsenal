import { expect, test, type APIRequestContext, type Browser, type Page } from '@playwright/test'

export const ADMIN = { email: 'admin@e2e.test', password: 'Admin-password-1', firstName: 'Ton', lastName: 'Kuypers' }
export const PASSWORD = 'Member-password-1'

let counter = 0
/** A unique e-mail address, so specs never trip over each other's accounts. */
export function uniqueEmail(prefix: string) {
  return `${prefix}.${Date.now().toString(36)}${(counter++).toString(36)}@e2e.test`
}

/** The page's request context shares its cookies, so API calls made here log the page in too. */
async function csrf(request: APIRequestContext) {
  const res = await request.get('/api/auth/csrf')
  expect(res.ok()).toBeTruthy()
  const state = await request.storageState()
  return state.cookies.find((c) => c.name === 'XSRF-TOKEN')?.value ?? ''
}

export async function apiCall(request: APIRequestContext, method: 'POST' | 'PUT' | 'DELETE', path: string, data?: unknown) {
  const token = await csrf(request)
  const res = await request.fetch(path, { method, data, headers: { 'X-XSRF-TOKEN': token } })
  if (!res.ok()) throw new Error(`${method} ${path} -> ${res.status()} ${await res.text()}`)
  const text = await res.text()
  return text ? JSON.parse(text) : null
}

export async function apiGet(request: APIRequestContext, path: string) {
  const res = await request.get(path)
  if (!res.ok()) throw new Error(`GET ${path} -> ${res.status()}`)
  return res.json()
}

/** Runs the first-run setup through the API when the setup spec has not done it (e.g. a single spec run). */
export async function ensureSetup(request: APIRequestContext) {
  const info = await apiGet(request, '/api/public/info')
  if (!info.setupRequired) return
  await apiCall(request, 'POST', '/api/setup', {
    setupKey: process.env.E2E_SETUP_KEY, ...ADMIN, language: 'nl', rangeMode: true, rangeName: 'Schietstand De Roos',
  })
}

export type Member = { id: number; email: string; firstName: string; lastName: string }

/** Registers a member through the API; the page is then signed in as that member. */
export async function registerMember(page: Page, firstName = 'Antonius', lastName = 'Kuypers'): Promise<Member> {
  await ensureSetup(page.request)
  const email = uniqueEmail(firstName.toLowerCase())
  const u = await apiCall(page.request, 'POST', '/api/auth/register', {
    email, password: PASSWORD, firstName, lastName, language: 'nl', acceptPrivacy: true, acceptRangeSharing: true,
  })
  return { id: u.id, email, firstName, lastName }
}

/** Fills in the profile fields the forms need, through the API. */
export async function completeProfile(page: Page) {
  const me = await apiGet(page.request, '/api/me')
  await apiCall(page.request, 'PUT', '/api/me', {
    ...me.profile,
    birthDate: '1985-04-12', birthPlace: 'Gent', nationalNumber: '85041212369', nationality: 'Belg',
    street: 'Kerkstraat', houseNumber: '12', postalCode: '9000', city: 'Gent', mobile: '0470123456',
  })
}

export async function login(page: Page, email: string, password: string) {
  await page.goto('/login')
  await page.locator('#login-email').fill(email)
  await page.locator('#login-password').fill(password)
  await page.locator('#login-submit').click()
}

export async function loginAsAdmin(page: Page) {
  await ensureSetup(page.request)
  await login(page, ADMIN.email, ADMIN.password)
  await acceptPrivacyIfAsked(page)
  await expect(page.locator('#nav-dashboard')).toBeVisible()
}

/** The privacy notice is shown once to accounts that have not accepted it yet (the admin from setup). */
export async function acceptPrivacyIfAsked(page: Page) {
  const accept = page.locator('#privacy-accept')
  await Promise.race([
    accept.waitFor({ state: 'visible', timeout: 5_000 }).catch(() => {}),
    page.locator('#nav-dashboard').waitFor({ state: 'visible', timeout: 5_000 }).catch(() => {}),
  ])
  if (await accept.isVisible()) await accept.click()
}

/** A 1×1 PNG, enough for photo uploads. */
export const PNG = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==',
  'base64',
)

/** A second, independent browser session (its own cookies), e.g. for another member. */
export async function newSession(browser: Browser) {
  const use = test.info().project.use
  const context = await browser.newContext({ baseURL: use.baseURL, locale: use.locale, viewport: use.viewport })
  return context.newPage()
}
