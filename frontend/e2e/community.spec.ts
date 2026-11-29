import { expect, test } from '@playwright/test'
import { newSession, registerMember } from './helpers'

test('post on the noticeboard and answer a listing with a message', async ({ page, browser }) => {
  const seller = await registerMember(page, 'Antonius', 'Kuypers')
  const title = 'Glock 17 lader ' + Date.now()
  await page.goto('/board')
  await page.locator('#board-add').click()
  await page.locator('#listing-title').fill(title)
  await page.locator('#listing-price').fill('25')
  await page.locator('#listing-save').click()
  // the dialog stays open so photos can be added; close it
  await expect(page.locator('#listing-delete')).toBeVisible()
  await page.locator('#listing-close').click()
  await expect(page.locator('[id^="listing-"]', { hasText: title })).toBeVisible()

  const buyer = await newSession(browser)
  const b = await registerMember(buyer, 'Josephus', 'Peeters')
  await buyer.goto('/board')
  await buyer.locator('[id^="listing-"]', { hasText: title }).click()
  await buyer.locator('#listing-message').fill('Is de lader nog beschikbaar?')
  await buyer.locator('#listing-send').click()

  // the seller finds the conversation and answers
  await page.goto('/messages')
  await page.locator('#conversation-' + b.id).click()
  await expect(page.locator('#message-thread')).toContainText('nog beschikbaar')
  await page.locator('#message-body').fill('Ja, kom gerust kijken.')
  await page.locator('#message-send').click()
  await expect(page.locator('#message-thread')).toContainText('kom gerust kijken')

  await buyer.goto('/messages?with=' + seller.id)
  await expect(buyer.locator('#message-thread')).toContainText('kom gerust kijken')
  await buyer.context().close()
})
