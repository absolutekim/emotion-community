import { expect, test } from '@playwright/test'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { bootstrapSession, makeTestAccount, navigateInApp } from './auth-helpers.ts'

const here = path.dirname(fileURLToPath(import.meta.url))
const screenshotDir = path.resolve(here, 'screenshots', 'unsaved-leave')

test.describe('unsaved leave dialog screenshots', () => {
  test('capture confirm at 390px and 1280px', async ({ page }) => {
    const account = makeTestAccount('leave_shot')
    await bootstrapSession(page, account)
    await navigateInApp(page, '/mypage')
    await page.locator('#diary-content').fill('스크린샷용 작성 중 본문')

    for (const viewport of [
      { width: 390, height: 844, name: '390px' },
      { width: 1280, height: 800, name: '1280px' },
    ]) {
      await page.setViewportSize({ width: viewport.width, height: viewport.height })
      await page.getByRole('navigation', { name: '주요 메뉴' }).getByRole('link', { name: '커뮤니티' }).click()
      await expect(page.getByText('저장하지 않은 내용이 사라집니다')).toBeVisible()
      const target = path.join(screenshotDir, `unsaved-leave-confirm-${viewport.name}.png`)
      await page.screenshot({ path: target, fullPage: true })
      await page.getByRole('button', { name: '계속 작성하기' }).click()
    }
  })
})