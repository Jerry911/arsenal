import { expect, test } from '@playwright/test'
import { acceptPrivacyIfAsked, ADMIN, apiGet } from './helpers'

test('first run: the setup key creates the administrator', async ({ page }) => {
  const info = await apiGet(page.request, '/api/public/info')
  test.skip(!info.setupRequired, 'this server has already been set up')

  // an unconfigured instance sends every visitor to the setup page
  await page.goto('/')
  await expect(page).toHaveURL(/\/setup$/)

  await page.locator('#setup-key').fill('WRONG-KEY-0000-0000')
  await page.locator('#setup-firstname').fill(ADMIN.firstName)
  await page.locator('#setup-lastname').fill(ADMIN.lastName)
  await page.locator('#setup-email').fill(ADMIN.email)
  await page.locator('#setup-password').fill(ADMIN.password)
  await page.locator('#setup-mode-range').check()
  await page.locator('#setup-range-name').fill('Schietstand De Roos')
  await page.locator('#setup-submit').click()
  await expect(page.getByRole('alert')).toBeVisible()
  await expect(page).toHaveURL(/\/setup$/)

  await page.locator('#setup-key').fill(process.env.E2E_SETUP_KEY!)
  await page.locator('#setup-submit').click()
  await expect(page).toHaveURL(/\/login$/)

  // the setup page is gone for good
  await page.goto('/setup')
  await expect(page).toHaveURL(/\/login$/)

  await page.locator('#login-email').fill(ADMIN.email)
  await page.locator('#login-password').fill(ADMIN.password)
  await page.locator('#login-submit').click()
  await acceptPrivacyIfAsked(page)
  await expect(page.locator('#nav-admin-users')).toBeVisible()
  await expect(page.locator('#nav-staff')).toBeVisible()
})
