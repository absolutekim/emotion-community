import { expect, test } from '@playwright/test'
import {
  assertLogoutSuccessUi,
  bootstrapSession,
  createCommunityPostViaUi,
  openCommunityPostFromList,
  expectMeAuthenticated,
  expectMeUnauthorized,
  loginViaUi,
  makeTestAccount,
  navigateInApp,
  performLogout,
  waitAuthUiReady,
} from './auth-helpers.ts'

test.describe('multi-tab auth sync', () => {
  test('logout in one tab clears personal data in another', async ({ browser }) => {
    const context = await browser.newContext()
    const pageA = await context.newPage()
    const pageB = await context.newPage()

    const account = makeTestAccount('tab_logout')
    await bootstrapSession(pageA, account)
    await pageB.goto('/mypage')
    await waitAuthUiReady(pageB)
    await expect(pageB.locator('.mypage-profile-hero')).toBeVisible()

    await navigateInApp(pageA, '/mypage')
    await expect(pageA.locator('.mypage-profile-hero')).toBeVisible()
    await navigateInApp(pageB, '/community')
    await expect(pageB.getByRole('button', { name: '로그아웃' })).toBeVisible()

    await performLogout(pageB)
    await assertLogoutSuccessUi(pageB)

    await pageA.reload()
    await expect(pageA.locator('.app-header__auth-inner').getByRole('button', { name: '로그인' })).toBeVisible()
    await expect(pageA.locator('.mypage-profile-hero')).toHaveCount(0)
    await expectMeUnauthorized(pageA)

    await context.close()
  })

  test('login in one tab is visible in another after sync', async ({ browser }) => {
    const context = await browser.newContext()
    const pageA = await context.newPage()
    const pageB = await context.newPage()

    const account = makeTestAccount('tab_login')
    await pageA.goto('/')
    await pageB.goto('/')

    await bootstrapSession(pageB, account)
    await pageA.reload()
    await expectMeAuthenticated(pageA)
    await expect(pageA.getByRole('button', { name: '로그아웃' })).toBeVisible()

    await context.close()
  })
})

test.describe('session expiry', () => {
  test('invalid session cookie shows expiry handling without breaking guest community', async ({ page }) => {
    const account = makeTestAccount('session_expire')
    await bootstrapSession(page, account)
    await navigateInApp(page, '/mypage')
    await expectMeAuthenticated(page)
    await page.locator('#diary-content').fill('세션 만료 검증 본문')
    await page.context().clearCookies()
    await page.getByRole('button', { name: '분석하고 저장' }).click()
    await expect(page.locator('.app-toast')).toContainText('로그인 시간이 만료되었습니다')
    await expect(
      page.locator('.app-header__auth-inner').getByRole('button', { name: '로그인' }),
    ).toBeVisible()
    await expectMeUnauthorized(page)

    await navigateInApp(page, '/community')
    await expect(page.getByRole('heading', { name: '커뮤니티' })).toBeVisible()
  })
})

test.describe('return navigation', () => {
  test('cancel login clears compose return target', async ({ page }) => {
    await page.goto('/community/posts/new')
    await waitAuthUiReady(page)
    await expect(page.getByRole('heading', { name: '글 쓰기' })).toBeVisible()
    await page.locator('.auth-panel').getByRole('button', { name: '닫기' }).click()
    await navigateInApp(page, '/')

    const account = makeTestAccount('return_cancel')
    await bootstrapSession(page, account)
    await expect(page).toHaveURL(/\/(\?.*)?$/)
  })
})

test.describe('account switch data isolation', () => {
  test('does not show previous account post ownership after switching users', async ({ page }) => {
    const accountA = makeTestAccount('switch_a')
    const accountB = makeTestAccount('switch_b')
    const title = `계정전환 ${Date.now()}`

    await bootstrapSession(page, accountA)
    const postId = await createCommunityPostViaUi(page, title, '본문')
    await expect(page.getByRole('button', { name: '수정' })).toBeVisible()
    await performLogout(page)
    await assertLogoutSuccessUi(page)

    await bootstrapSession(page, accountB)
    await openCommunityPostFromList(page, postId, title)
    await expect(page.getByRole('button', { name: '수정' })).toHaveCount(0)
  })
})