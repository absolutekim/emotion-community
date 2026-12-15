import { expect, test } from '@playwright/test'
import { invalidateServerSessionKeepingBrowserCookies } from './session-invalidate.ts'
import {
  bootstrapSession,
  loginViaUi,
  makeTestAccount,
  navigateInApp,
  performLogout,
} from './auth-helpers.ts'

const DIARY_DRAFT = '임시 일기 복구 검증 본문'
const POST_TITLE = '임시 글 제목'
const POST_BODY = '임시 글 본문'

test.describe('draft recovery A – same user re-login', () => {
  test('restores diary and compose drafts after server session loss', async ({ page }) => {
    const account = makeTestAccount('draft_a')
    await bootstrapSession(page, account)
    await navigateInApp(page, '/mypage')
    await page.locator('#diary-content').fill(DIARY_DRAFT)

    await invalidateServerSessionKeepingBrowserCookies(page)
    await page.getByRole('button', { name: '분석하고 저장' }).click()
    await expect(page.locator('.app-toast')).toContainText('로그인 시간이 만료되었습니다')
    await expect(page.locator('#diary-content')).toHaveValue('')

    await loginViaUi(page, account)
    await expect(page.locator('#diary-content')).toHaveValue(DIARY_DRAFT)
    await expect(page.getByRole('article', { name: '일기 목록' })).toHaveCount(0)

    await navigateInApp(page, '/community/posts/new')
    await page.locator('#community-title').fill(POST_TITLE)
    await page.locator('#community-body').fill(POST_BODY)
    await invalidateServerSessionKeepingBrowserCookies(page)
    await page.getByRole('button', { name: '공개 글 올리기' }).click()
    await expect(page.locator('.app-toast')).toContainText('로그인 시간이 만료되었습니다')

    await loginViaUi(page, account)
    await expect(page.locator('#community-title')).toHaveValue(POST_TITLE)
    await expect(page.locator('#community-body')).toHaveValue(POST_BODY)
  })
})

test.describe('draft recovery B – other user login', () => {
  test('discards user A drafts when user B logs in', async ({ page }) => {
    const accountA = makeTestAccount('draft_b_a')
    const accountB = makeTestAccount('draft_b_b')
    await bootstrapSession(page, accountA)
    await navigateInApp(page, '/mypage')
    await page.locator('#diary-content').fill(DIARY_DRAFT)
    await invalidateServerSessionKeepingBrowserCookies(page)
    await page.getByRole('button', { name: '분석하고 저장' }).click()
    await expect(page.locator('#diary-content')).toHaveValue('')

    await bootstrapSession(page, accountB)
    await navigateInApp(page, '/mypage')
    await expect(page.locator('#diary-content')).toHaveValue('')

    await performLogout(page)
    await loginViaUi(page, accountA)
    await navigateInApp(page, '/mypage')
    await expect(page.locator('#diary-content')).toHaveValue('')
  })
})

test.describe('draft recovery C – explicit logout', () => {
  test('does not keep drafts after logout and re-login', async ({ page }) => {
    const account = makeTestAccount('draft_c')
    await bootstrapSession(page, account)
    await navigateInApp(page, '/mypage')
    await page.locator('#diary-content').fill(DIARY_DRAFT)
    await performLogout(page)
    await expect(page).toHaveURL(/\/(\?.*)?$/)

    await loginViaUi(page, account)
    await navigateInApp(page, '/mypage')
    await expect(page.locator('#diary-content')).toHaveValue('')
  })
})

// 30-minute TTL: covered by Vitest authComposerDraftStore.test.ts (no production test hooks).