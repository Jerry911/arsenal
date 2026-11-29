import { expect, test } from '@playwright/test'
import { apiGet, ensureSetup } from './helpers'

test('anyone can practise the theory exam without an account', async ({ page }) => {
  await ensureSetup(page.request)
  const banks = await apiGet(page.request, '/api/public/exam/banks')
  expect(banks[0].questionCount).toBeGreaterThan(100)

  await page.goto('/exam')
  await page.locator('#exam-mode-practice').check()
  await page.locator('#exam-start').click()
  await expect(page.locator('#exam-question')).toBeVisible()

  // questions are shuffled; answer whatever comes first, then check the feedback appears
  await page.locator('#exam-option-0').check()
  await page.locator('#exam-check').click()
  await expect(page.locator('#exam-feedback-correct, #exam-feedback-wrong')).toBeVisible()
  await page.locator('#exam-next').click()
  await expect(page.locator('#exam-question')).toBeVisible()
})

test('an exam can be finished early and shows a score', async ({ page }) => {
  await ensureSetup(page.request)
  await page.goto('/exam')
  await page.locator('#exam-mode-exam').check()
  await page.locator('#exam-start').click()
  await page.locator('#exam-option-0').check()
  await page.locator('#exam-next').click()
  await page.locator('#exam-finish').click()
  await expect(page.locator('#exam-result')).toBeVisible()
})
