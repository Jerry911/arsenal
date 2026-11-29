import { expect, test } from '@playwright/test'
import { registerMember } from './helpers'

test('on a phone the menu folds away and the page does not scroll sideways', async ({ page }) => {
  await registerMember(page)
  await page.goto('/')
  await expect(page.locator('#menu-toggle')).toBeVisible()
  await expect(page.locator('#nav-weapons')).not.toBeInViewport()
  await page.locator('#menu-toggle').click()
  await page.locator('#nav-weapons').click()
  await expect(page).toHaveURL(/\/weapons$/)
  await expect(page.locator('#weapon-add')).toBeVisible()

  for (const path of ['/', '/weapons', '/licences', '/model4', '/range', '/log', '/profile']) {
    await page.goto(path)
    await expect(page.locator('main h1')).toBeVisible()
    const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)
    expect(overflow, path).toBeLessThanOrEqual(1)
  }
})
