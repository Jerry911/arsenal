import { expect, test } from '@playwright/test'
import { apiGet, loginAsAdmin, registerMember } from './helpers'

test('complete the profile, then fill in a Model 4 request', async ({ page }) => {
  await registerMember(page)

  // the wizard will not start before the profile has what the form needs
  await page.goto('/model4')
  await expect(page.locator('#m4-next')).toBeDisabled()

  await page.goto('/profile')
  await page.locator('#profile-birthdate').fill('1985-04-12')
  await page.locator('#profile-birthplace').fill('Gent')
  await page.locator('#profile-national-number').fill('85.04.12-123.69')
  await page.locator('#profile-nationality').fill('Belg')
  await page.locator('#profile-street').fill('Kerkstraat')
  await page.locator('#profile-house-number').fill('12')
  await page.locator('#profile-postal-code').fill('9000')
  await page.locator('#profile-city').fill('Gent')
  await page.locator('#profile-mobile').fill('0470 12 34 56')
  await page.locator('#profile-save').click()
  await expect(page.locator('#profile-saved')).toBeVisible()

  await page.goto('/model4')
  await expect(page.locator('#m4-profile-ok')).toBeVisible()
  // the province follows from the postal code
  await expect(page.locator('#m4-province')).toHaveValue('OOST_VLAANDEREN')
  await page.locator('#m4-next').click()

  await page.locator('#w0-make').fill('CZ')
  await page.locator('#w0-model').fill('Shadow 2')
  await page.locator('#w0-calibre').fill('9x19')
  await page.locator('#m4-next').click()

  await page.locator('#m4-reason-SPORT_SHOOTING').check()
  await page.locator('#m4-next').click()

  const popup = page.waitForEvent('popup')
  await page.locator('#m4-generate').click()
  await expect(page.locator('#m4-done')).toBeVisible()
  await (await popup).close()

  const [request] = await apiGet(page.request, '/api/model4/requests')
  const pdf = await page.request.get(`/api/model4/requests/${request.id}/pdf`)
  expect(pdf.headers()['content-type']).toContain('application/pdf')
  expect((await pdf.body()).subarray(0, 4).toString()).toBe('%PDF')
})

test('the Flemish provinces come with their official form, ready to adjust', async ({ page }) => {
  await loginAsAdmin(page)
  await page.goto('/admin/templates')
  const row = page.locator('tr', { hasText: 'Oost-Vlaanderen' })
  await expect(row).toContainText('Officieel formulier meegeleverd')
  await row.click()
  await page.locator('#tpl-filter').fill('Rijksregister')
  await expect(page.getByLabel('Rijksregisternummer', { exact: true })).toHaveValue('applicant.nationalNumber')
  // nothing changed yet, so nothing to reset
  await expect(page.locator('#tpl-reset')).toHaveCount(0)

  // the test button fills the form with the sample applicant
  const res = await page.request.get('/api/admin/templates/OOST_VLAANDEREN/test?form=MODEL4')
  expect(res.headers()['content-type']).toContain('application/pdf')
  expect((await res.body()).length).toBeGreaterThan(50_000)
})
