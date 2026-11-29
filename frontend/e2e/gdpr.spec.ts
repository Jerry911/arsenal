import { readFile } from 'node:fs/promises'
import { expect, test } from '@playwright/test'
import { apiCall, login, PASSWORD, registerMember } from './helpers'

test('members download all their data', async ({ page }) => {
  const m = await registerMember(page)
  await apiCall(page.request, 'POST', '/api/weapons', { make: 'Glock', model: '19', category: 'PISTOL', status: 'OWNED' })
  await page.goto('/profile')

  const download = page.waitForEvent('download')
  await page.locator('#profile-export-json').click()
  const file = await (await download).path()
  const data = JSON.parse(await readFile(file, 'utf8'))
  expect(JSON.stringify(data)).toContain(m.email)
  expect(JSON.stringify(data)).toContain('Glock')

  const zip = page.waitForEvent('download')
  await page.locator('#profile-export-zip').click()
  expect((await zip).suggestedFilename()).toMatch(/\.zip$/)
})

test('members delete their account and everything in it', async ({ page }) => {
  const m = await registerMember(page)
  await page.goto('/profile')
  await page.locator('#profile-delete').click()
  await page.locator('#delete-password').fill(PASSWORD)
  await page.locator('#delete-confirm').click()
  await expect(page).toHaveURL(/\/login$/)

  await login(page, m.email, PASSWORD)
  await expect(page.getByRole('alert')).toBeVisible()
  await expect(page).toHaveURL(/\/login$/)
})
