import { expect, test } from '@playwright/test'
import { waitAuthUiReady } from './auth-helpers.ts'

for (const viewport of [
  { width: 390, height: 844 },
  { width: 1280, height: 720 },
]) {
  test(`guest compose can open login from header at ${viewport.width}px`, async ({ page }) => {
    await page.setViewportSize(viewport)
    await page.goto('/community/posts/new')
    await waitAuthUiReady(page)
    await page.locator('.app-header__auth-inner').getByRole('button', { name: '로그인' }).click()
    await expect(
      page.locator('form.auth-panel').filter({ has: page.getByRole('heading', { name: '로그인' }) }),
    ).toBeVisible()
  })
}