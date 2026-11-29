import { expect, test } from '@playwright/test'
import { apiCall, loginAsAdmin, newSession, registerMember } from './helpers'

test('a member checks in and out; the visit lands in the shooting log', async ({ page }) => {
  await registerMember(page)
  await page.goto('/range')
  await page.locator('#range-lane').fill('4')
  await page.locator('#range-checkin').click()
  await expect(page.locator('#range-status-in')).toContainText('4')
  await page.locator('#range-checkout').click()
  await expect(page.locator('#range-checkin')).toBeVisible()

  await page.goto('/log')
  await expect(page.locator('tbody tr')).toHaveCount(1)
  await expect(page.locator('tbody .cell-sub')).toHaveCount(1) // "from the range"
})

test('a member without range consent is asked first', async ({ page }) => {
  await registerMember(page)
  await apiCall(page.request, 'POST', '/api/me/range-consent', { accepted: false })
  await page.goto('/range')
  await page.locator('#range-consent').click()
  await expect(page.locator('#range-checkin')).toBeVisible()
})

test('staff check members in and out at the desk', async ({ page, browser }) => {
  const member = await newSession(browser)
  const m = await registerMember(member, 'Josephus', 'Vermeulen')

  await loginAsAdmin(page)
  await page.goto('/staff')
  await page.locator('#staff-search').fill('Vermeulen')
  await page.locator('#member-checkin-' + m.id).click()
  await expect(page.locator('#present-' + m.id)).toBeVisible()

  // the member sees the check-in on their own page
  await member.goto('/range')
  await expect(member.locator('#range-status-in')).toBeVisible()

  await page.locator('#present-checkout-' + m.id).click()
  await expect(page.locator('#present-' + m.id)).toHaveCount(0)
  await member.context().close()
})

test('the shooting log counts sessions towards renewal', async ({ page }) => {
  await registerMember(page)
  await page.goto('/log')
  await page.locator('#log-add').click()
  await page.locator('#log-date').fill(new Date().toISOString().slice(0, 10))
  await page.locator('#log-club').fill('KSV De Roos')
  await page.locator('#log-signed-by').fill('J. Peeters, voorzitter')
  await page.locator('#log-save').click()
  await expect(page.locator('tbody tr')).toHaveCount(1)
  await expect(page.locator('tbody')).toContainText('J. Peeters')
})
