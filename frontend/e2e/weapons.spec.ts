import { expect, test } from '@playwright/test'
import { apiGet, newSession, PNG, registerMember } from './helpers'

test.beforeEach(async ({ page }) => {
  await registerMember(page)
})

test('add a weapon, attach a photo and see it in the list', async ({ page }) => {
  await page.goto('/weapons')
  await page.locator('#weapon-add').click()
  await page.locator('#weapon-make').fill('CZ')
  await page.locator('#weapon-model').fill('Shadow 2')
  await page.locator('#weapon-calibre').fill('9x19')
  await page.locator('#weapon-serial').fill('B123456')
  await page.locator('#weapon-save').click()

  // once saved, the files tab opens up
  await page.locator('#weapon-tab-files').click()
  await page.locator('#files-photo-input').setInputFiles({ name: 'shadow.png', mimeType: 'image/png', buffer: PNG })
  await expect(page.locator('#files-photos img')).toHaveCount(1)
  await page.locator('#weapon-close').click()

  const [w] = await apiGet(page.request, '/api/weapons')
  expect(w).toMatchObject({ make: 'CZ', model: 'Shadow 2', serialNumber: 'B123456' })
  const row = page.locator('#weapon-row-' + w.id)
  await expect(row).toContainText('Shadow 2')
  await expect(row.locator('img')).toHaveAttribute('src', /\/api\/attachments\/\d+/)
})

test('import weapons from a spreadsheet export', async ({ page }) => {
  const csv = 'Merk;Model;Kaliber;Serienummer\nGlock;17;9x19;ABC001\nBrowning;Buck Mark;.22 LR;BM777\n'
  await page.goto('/weapons')
  await page.locator('#weapon-import').click()
  await page.locator('#import-file').setInputFiles({ name: 'wapens.csv', mimeType: 'text/csv', buffer: Buffer.from(csv) })
  await expect(page.locator('#import-count')).toContainText('2')
  await page.locator('#import-confirm').click()
  await expect(page.locator('#import-done')).toBeVisible()

  const list = await apiGet(page.request, '/api/weapons')
  expect(list.map((w: { make: string }) => w.make).sort()).toEqual(['Browning', 'Glock'])
})

test('members only ever see their own weapons', async ({ page, browser }) => {
  await page.goto('/weapons')
  await page.locator('#weapon-add').click()
  await page.locator('#weapon-make').fill('Walther')
  await page.locator('#weapon-save').click()
  const [mine] = await apiGet(page.request, '/api/weapons')

  const other = await newSession(browser)
  await registerMember(other, 'Josephus', 'Peeters')
  expect(await apiGet(other.request, '/api/weapons')).toEqual([])
  const res = await other.request.get(`/api/weapons/${mine.id}`)
  expect([403, 404]).toContain(res.status())
  await other.context().close()
})
