import { expect, test } from '@playwright/test'
import {
  bootstrapSession,
  createCommunityPostViaUi,
  makeTestAccount,
} from './auth-helpers.ts'
import { invalidateServerSessionKeepingBrowserCookies } from './session-invalidate.ts'
import { loginViaUi } from './auth-helpers.ts'

const LEAVE_MSG = '저장하지 않은 내용이 사라집니다'

async function expectLeaveDialog(page: import('@playwright/test').Page) {
  await expect(page.getByRole('dialog', { name: '작성 중' })).toBeVisible()
  await expect(page.getByText(LEAVE_MSG)).toBeVisible()
}

async function buildMypageViaClientNav(page: import('@playwright/test').Page) {
  await page.goto('/')
  await page.getByRole('navigation', { name: '주요 메뉴' }).getByRole('link', { name: '마이페이지' }).click()
  await expect(page.getByRole('heading', { name: '일기 쓰기' })).toBeVisible()
}

test.describe('unsaved leave — browser history (useBlocker)', () => {
  test('goBack shows dialog; stay keeps URL, input; leave navigates once', async ({ page }) => {
    const account = makeTestAccount('hist_back')
    await bootstrapSession(page, account)
    await buildMypageViaClientNav(page)
    await page.locator('#diary-content').fill('방문 기록 뒤로가기 검증')
    const urlMypage = page.url()

    await page.goBack()
    await expectLeaveDialog(page)
    await page.getByRole('button', { name: '계속 작성하기' }).click()
    await expect(page).toHaveURL(urlMypage)
    await expect(page.locator('#diary-content')).toHaveValue('방문 기록 뒤로가기 검증')

    await page.goBack()
    await expectLeaveDialog(page)
    await page.getByRole('button', { name: '나가기' }).click()
    await expect(page).toHaveURL(/\/(\?.*)?$/)
  })

  test('goForward after stay restores forward entry without extra dialog', async ({ page }) => {
    const account = makeTestAccount('hist_fwd')
    await bootstrapSession(page, account)
    await buildMypageViaClientNav(page)
    await page.locator('#diary-content').fill('앞으로가기 검증')
    const urlMypage = page.url()

    await page.goBack()
    await expectLeaveDialog(page)
    await page.getByRole('button', { name: '계속 작성하기' }).click()
    await expect(page).toHaveURL(urlMypage)

    await page.goForward()
    await expect(page).toHaveURL(urlMypage)
    await expect(page.locator('#diary-content')).toHaveValue('앞으로가기 검증')
    await expect(page.getByText(LEAVE_MSG)).not.toBeVisible()
  })

  test('repeat stay/leave does not lose forward history', async ({ page }) => {
    const account = makeTestAccount('hist_repeat')
    await bootstrapSession(page, account)
    await page.goto('/')
    await page.getByRole('navigation', { name: '주요 메뉴' }).getByRole('link', { name: '커뮤니티' }).click()
    await expect(page.getByRole('heading', { name: '커뮤니티' })).toBeVisible()
    await page.getByRole('navigation', { name: '주요 메뉴' }).getByRole('link', { name: '마이페이지' }).click()
    await expect(page.getByRole('heading', { name: '일기 쓰기' })).toBeVisible()
    await page.locator('#diary-content').fill('반복 취소 확정 검증')

    for (let attempt = 0; attempt < 2; attempt += 1) {
      await expect(page.locator('#diary-content')).toHaveValue('반복 취소 확정 검증')
      await page.goBack({ waitUntil: 'domcontentloaded' })
      await expectLeaveDialog(page)
      await page.getByRole('button', { name: '계속 작성하기' }).click()
      await expect(page).toHaveURL(/\/mypage/)
    }

    await expect(page.locator('#diary-content')).toHaveValue('반복 취소 확정 검증')
    await page.goBack({ waitUntil: 'domcontentloaded' })
    await expectLeaveDialog(page)
    await page.getByRole('button', { name: '나가기' }).click()
    await expect(page).toHaveURL(/\/community/)

    await page.goForward()
    await expect(page).toHaveURL(/\/mypage/)
    await expect(page.locator('#diary-content')).toHaveValue('')
  })

  test('community list/detail with query params: back respects return page', async ({ page }) => {
    const account = makeTestAccount('hist_query')
    await bootstrapSession(page, account)
    const title = `쿼리 이탈 ${Date.now()}`
    const postId = await createCommunityPostViaUi(page, title, '본문')

    await page.goto(`/community/posts/${postId}?returnPage=2`)
    await page.getByRole('button', { name: '댓글', exact: true }).click()
    await page.locator(`#comment-body-${postId}`).fill('상세 댓글 초안')

    await page.getByRole('link', { name: '목록으로' }).click()
    await expectLeaveDialog(page)
    await page.getByRole('button', { name: '나가기' }).click()
    await expect(page).toHaveURL(/\/community\?page=2/)

    await page.goBack()
    await expect(page).toHaveURL(new RegExp(`/community/posts/${postId}`))
    await page.goForward()
    await expect(page).toHaveURL(/\/community\?page=2/)
  })

  test('no leave dialog on session expiry save attempt', async ({ page }) => {
    const account = makeTestAccount('hist_sess')
    await bootstrapSession(page, account)
    await page.goto('/mypage')
    await page.locator('#diary-content').fill('세션 만료 시 경고 없음')

    await invalidateServerSessionKeepingBrowserCookies(page)
    await page.getByRole('button', { name: '분석하고 저장' }).click()
    await expect(page.locator('.app-toast')).toContainText('로그인 시간이 만료되었습니다')
    await expect(page.getByText(LEAVE_MSG)).not.toBeVisible()
  })

  test('router regression: direct URL, re-login, logout', async ({ page }) => {
    const account = makeTestAccount('hist_regress')
    await bootstrapSession(page, account)
    await page.goto('/community/posts/new')
    await expect(page.getByRole('heading', { name: '글 쓰기' })).toBeVisible()

    await page.goto('/mypage')
    await page.locator('#diary-content').fill('직접 접속 회귀')
    await invalidateServerSessionKeepingBrowserCookies(page)
    await page.getByRole('button', { name: '분석하고 저장' }).click()
    await expect(page.locator('.app-toast')).toContainText('로그인 시간이 만료되었습니다')
    await loginViaUi(page, account)
    await page
      .getByRole('navigation', { name: '주요 메뉴' })
      .getByRole('link', { name: '마이페이지' })
      .click()
    await expect(page.locator('#diary-content')).toHaveValue('직접 접속 회귀')

    await page.getByRole('button', { name: '로그아웃' }).click()
    await page.getByRole('button', { name: '나가기' }).click()
    await expect(page).toHaveURL(/\/(\?.*)?$/)
  })
})