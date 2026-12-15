import { expect, test } from '@playwright/test'
import fs from 'node:fs'
import path from 'node:path'
import {
  assertLogoutSuccessUi,
  assertNoOwnerActions,
  assertNoPersonalMypageContent,
  bootstrapSession,
  createCommunityPostViaUi,
  deleteCommunityPostViaUi,
  openCommunityPostFromList,
  expectMeAuthenticated,
  expectMeUnauthorized,
  loginViaUi,
  makeTestAccount,
  navigateInApp,
  performLogout,
} from './auth-helpers.ts'

const screenshotDir = path.join(process.cwd(), 'e2e-artifacts', 'logout-toast-screenshots')

test.describe.configure({ mode: 'serial' })

test.describe('logout success by page', () => {
  for (const scenario of [
    { name: 'home', path: '/' },
    { name: 'mypage', path: '/mypage' },
    { name: 'community-list', path: '/community' },
  ] as const) {
    test(`logout from ${scenario.name}`, async ({ page }) => {
      const account = makeTestAccount(scenario.name)
      await bootstrapSession(page, account)
      await navigateInApp(page, scenario.path)
      await expect(page.getByRole('button', { name: '로그아웃' })).toBeVisible()

      await performLogout(page)
      await assertLogoutSuccessUi(page)

      if (scenario.path === '/mypage') {
        await navigateInApp(page, '/mypage')
        await assertNoPersonalMypageContent(page)
      }
      await page.reload()
      await expect(page.locator('.app-header__auth-inner').getByRole('button', { name: '로그인' })).toBeVisible()
      await expectMeUnauthorized(page)
      await assertNoOwnerActions(page)
    })
  }

  test('logout from community post detail', async ({ page }) => {
    const account = makeTestAccount('detail')
    await bootstrapSession(page, account)
    const title = `PW상세 ${Date.now()}`
    const postId = await createCommunityPostViaUi(page, title, 'logout e2e 본문')
    await expect(page.getByRole('button', { name: '수정' })).toBeVisible()

    await performLogout(page)
    await assertLogoutSuccessUi(page)

    await openCommunityPostFromList(page, postId, title)
    await assertNoOwnerActions(page)
    await page.reload()
    await assertNoOwnerActions(page)

    await loginViaUi(page, account)
    await deleteCommunityPostViaUi(page, postId, title)
  })

  test('logout from community compose', async ({ page }) => {
    const account = makeTestAccount('compose')
    await bootstrapSession(page, account)
    await navigateInApp(page, '/community/posts/new')

    await performLogout(page)
    await assertLogoutSuccessUi(page)
    await page.goBack()
    await page.reload()
    await expect(page.locator('.app-header__auth-inner').getByRole('button', { name: '로그인' })).toBeVisible()
  })
})

test.describe('logout failure', () => {
  test('does not navigate home or show toast when logout API fails', async ({ page }) => {
    const account = makeTestAccount('fail')
    await bootstrapSession(page, account)
    await navigateInApp(page, '/community')

    await page.route('**/api/auth/logout', async (route) => {
      await route.fulfill({ status: 500, body: '{}' })
    })

    await page.getByRole('button', { name: '로그아웃' }).click()
    await expect(page.getByRole('heading', { name: '커뮤니티' })).toBeVisible()
    await expect(page.locator('.app-toast')).toHaveCount(0)
    await expect(page.getByRole('button', { name: '로그아웃' })).toBeVisible()
    await expectMeAuthenticated(page)
  })
})

async function ensureTheme(page: import('@playwright/test').Page, theme: 'day' | 'night') {
  const label = await page.locator('.theme-toggle__text').textContent()
  const isDay = label?.includes('낮')
  if (theme === 'night' && isDay) {
    await page.getByRole('button', { name: '밤 테마로 전환' }).click()
  }
  if (theme === 'day' && !isDay) {
    await page.getByRole('button', { name: '낮 테마로 전환' }).click()
  }
}

test.describe('logout toast screenshots', () => {
  test('capture day/night toast at 390px and 1280px', async ({ page }) => {
    fs.mkdirSync(screenshotDir, { recursive: true })
    const widths = [390, 1280] as const
    const themes = ['day', 'night'] as const

    for (const width of widths) {
      for (const theme of themes) {
        const account = makeTestAccount(`shot_${theme}_${width}`)
        await bootstrapSession(page, account)
        await page.setViewportSize({ width, height: 800 })
        await navigateInApp(page, '/community')
        await ensureTheme(page, theme)

        const logoutResponse = page.waitForResponse(
          (response) =>
            response.url().includes('/api/auth/logout') && response.request().method() === 'POST',
        )
        await page.getByRole('button', { name: '로그아웃' }).click()
        await logoutResponse

        const toast = page.locator('.app-toast')
        await expect(toast).toBeVisible()
        await page.screenshot({
          path: path.join(screenshotDir, `logout-toast-${theme}-${width}px.png`),
          fullPage: false,
        })
        await expect(toast).toBeHidden({ timeout: 3_200 })
      }
    }
  })
})