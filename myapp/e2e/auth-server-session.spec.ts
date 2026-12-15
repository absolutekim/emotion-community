import { expect, test } from '@playwright/test'
import { invalidateServerSessionKeepingBrowserCookies } from './session-invalidate.ts'
import {
  bootstrapSession,
  createCommunityPostViaUi,
  loginViaUi,
  makeTestAccount,
  navigateInApp,
  openProfileEditDialog,
} from './auth-helpers.ts'

test.describe('server session invalidated with cookie retained', () => {
  test('diary save, post create, comment, and nickname see expiry handling', async ({ page }) => {
    const account = makeTestAccount('srv_sess')
    await bootstrapSession(page, account)

    await navigateInApp(page, '/mypage')
    await page.locator('#diary-content').fill('서버 세션 만료 검증 일기')
    await invalidateServerSessionKeepingBrowserCookies(page)
    await page.getByRole('button', { name: '분석하고 저장' }).click()
    await expect(page.locator('.app-toast')).toContainText('로그인 시간이 만료되었습니다')

    await loginViaUi(page, account)
    const title = `세션댓글 ${Date.now()}`
    const postId = await createCommunityPostViaUi(page, title, '댓글 테스트 본문')

    await invalidateServerSessionKeepingBrowserCookies(page)
    await navigateInApp(page, '/community/posts/new')
    await page.locator('#community-title').fill('만료후 제목')
    await page.locator('#community-body').fill('만료후 본문')
    await page.getByRole('button', { name: '공개 글 올리기' }).click()
    await expect(page.locator('.app-toast')).toContainText('로그인 시간이 만료되었습니다')

    await loginViaUi(page, account)
    await page.goto(`/community/posts/${postId}`)
    await page.getByRole('button', { name: '댓글' }).first().click()
    const commentArea = page.locator('textarea').filter({ hasText: '' }).last()
    await commentArea.fill('세션 만료 댓글 시도')
    await invalidateServerSessionKeepingBrowserCookies(page)
    await page.getByRole('button', { name: '댓글 등록' }).click()
    await expect(page.locator('.app-toast')).toContainText('로그인 시간이 만료되었습니다')

    await loginViaUi(page, account)
    await navigateInApp(page, '/mypage')
    await openProfileEditDialog(page)
    await page.locator('#profile-nickname').fill('세션테스트')
    await invalidateServerSessionKeepingBrowserCookies(page)
    await page.getByRole('button', { name: /닉네임 (설정|저장)/ }).click()
    await expect(page.locator('.app-toast')).toContainText('로그인 시간이 만료되었습니다')
  })
})