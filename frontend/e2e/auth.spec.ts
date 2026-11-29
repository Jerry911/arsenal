import { expect, test } from '@playwright/test'
import { ensureSetup, login, PASSWORD, registerMember, uniqueEmail } from './helpers'

test.beforeEach(async ({ page }) => ensureSetup(page.request))

test('register, sign out and sign in again', async ({ page }) => {
  const email = uniqueEmail('register')
  await page.goto('/login')
  await page.locator('#link-register').click()
  await page.locator('#register-firstname').fill('Antonius')
  await page.locator('#register-lastname').fill('Kuypers')
  await page.locator('#register-email').fill(email)
  await page.locator('#register-password').fill(PASSWORD)
  // the privacy notice (and on a range, the data sharing) must be accepted first
  await expect(page.locator('#register-submit')).toBeDisabled()
  await page.locator('#register-privacy').check()
  await page.locator('#register-range').check()
  await page.locator('#register-submit').click()
  await expect(page).toHaveURL(/\/profile$/)

  await page.locator('#logout').click()
  await expect(page).toHaveURL(/\/login$/)

  await login(page, email, 'not-the-password')
  await expect(page.getByRole('alert')).toBeVisible()
  await expect(page).toHaveURL(/\/login$/)

  await login(page, email, PASSWORD)
  await expect(page.locator('#nav-dashboard')).toBeVisible()
  // ordinary members do not see the admin or staff pages
  await expect(page.locator('#nav-admin-users')).toHaveCount(0)
  await expect(page.locator('#nav-staff')).toHaveCount(0)
})

test('private pages need a session', async ({ page }) => {
  await page.goto('/weapons')
  await expect(page).toHaveURL(/\/login$/)
  const res = await page.request.get('/api/weapons')
  expect(res.status()).toBe(401)
})

test('the interface speaks Dutch, French and English', async ({ page }) => {
  await registerMember(page)
  await page.goto('/')
  await page.locator('#lang-fr').click()
  await expect(page.locator('#nav-weapons')).toHaveText(/Armes/)
  await page.locator('#lang-en').click()
  await expect(page.locator('#nav-weapons')).toHaveText(/Weapons/)
  await page.locator('#lang-nl').click()
  await expect(page.locator('#nav-weapons')).toHaveText(/Wapens/)
})
