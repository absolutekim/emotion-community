import { expect, test } from '@playwright/test'
import {
  bootstrapSession,
  confirmUnsavedLeaveIfOpen,
  makeTestAccount,
  navigateInApp,
  performLogout,
} from './auth-helpers.ts'

test.describe('unsaved leave guard', () => {
  test('allows navigation when compose is empty', async ({ page }) => {
    const account = makeTestAccount('leave_clean')
    await bootstrapSession(page, account)
    await navigateInApp(page, '/mypage')
    await navigateInApp(page, '/community')
    await expect(page.getByRole('heading', { name: '커뮤니티' })).toBeVisible()
  })

  test('warns on tab navigation and respects stay vs leave', async ({
    page,
  }) => {
    const account = makeTestAccount('leave_nav')
    await bootstrapSession(page, account)
    await navigateInApp(page, '/mypage')
    await page.locator('#diary-content').fill('이탈 경고 검증 본문')
    await page.getByRole('navigation', { name: '주요 메뉴' }).getByRole('link', { name: '커뮤니티' }).click()
    await expect(page.getByText('저장하지 않은 내용이 사라집니다')).toBeVisible()

    await page.getByRole('button', { name: '계속 작성하기' }).click()
    await expect(page.locator('#diary-content')).toHaveValue('이탈 경고 검증 본문')
    await expect(page.getByRole('heading', { name: '일기 쓰기' })).toBeVisible()

    await page.getByRole('navigation', { name: '주요 메뉴' }).getByRole('link', { name: '커뮤니티' }).click()
    await page.getByRole('button', { name: '나가기' }).click()
    await expect(page.getByRole('heading', { name: '커뮤니티' })).toBeVisible()
  })

  test('leave dialog inherits theme tokens with opaque panel (day and night)', async ({
    page,
  }) => {
    const account = makeTestAccount('leave_opaque')
    await bootstrapSession(page, account)
    await navigateInApp(page, '/mypage')
    const draft = '불투명 패널 검증 본문'
    await page.locator('#diary-content').fill(draft)

    const expectOpaquePanelThenStay = async () => {
      await page.getByRole('navigation', { name: '주요 메뉴' }).getByRole('link', { name: '커뮤니티' }).click()
      await expect(page.getByText('저장하지 않은 내용이 사라집니다')).toBeVisible()
      const panel = await page.locator('dialog.unsaved-leave-dialog').evaluate((el) => {
        const shell = document.querySelector('.app-shell')
        const surface = shell
          ? getComputedStyle(shell).getPropertyValue('--ec-surface').trim()
          : ''
        return { surface, dialogBg: getComputedStyle(el).backgroundColor }
      })
      expect(panel.surface).not.toBe('')
      expect(panel.dialogBg).not.toBe('rgba(0, 0, 0, 0)')
      await page.getByRole('button', { name: '계속 작성하기' }).click()
      await expect(page.locator('#diary-content')).toHaveValue(draft)
    }

    await expectOpaquePanelThenStay()
    await page.getByRole('button', { name: '밤 테마로 전환' }).click()
    await expectOpaquePanelThenStay()
    await page.getByRole('button', { name: '낮 테마로 전환' }).click()

    await page.getByRole('navigation', { name: '주요 메뉴' }).getByRole('link', { name: '커뮤니티' }).click()
    await page.getByRole('button', { name: '나가기' }).click()
    await expect(page.getByRole('heading', { name: '커뮤니티' })).toBeVisible()
  })

  test('logout shows confirm and can cancel', async ({ page }) => {
    const account = makeTestAccount('leave_logout')
    await bootstrapSession(page, account)
    await navigateInApp(page, '/mypage')
    await page.locator('#diary-content').fill('로그아웃 취소 검증')
    await page.getByRole('button', { name: '로그아웃' }).click()
    await expect(page.getByText('저장하지 않은 내용이 사라집니다')).toBeVisible()
    await page.getByRole('button', { name: '계속 작성하기' }).click()
    await expect(page.locator('#diary-content')).toHaveValue('로그아웃 취소 검증')
    await expect(page.getByRole('button', { name: '로그아웃' })).toBeVisible()
  })

  test('no warning after successful diary save', async ({ page }) => {
    const account = makeTestAccount('leave_saved')
    await bootstrapSession(page, account)
    await navigateInApp(page, '/mypage')
    await page.locator('#diary-content').fill('저장 후 이동 검증 본문')
    await page.getByRole('button', { name: '분석하고 저장' }).click()
    await expect(page.locator('#diary-content')).toHaveValue('', { timeout: 60_000 })
    await navigateInApp(page, '/community')
    await expect(
      page.getByText('저장하지 않은 내용이 사라집니다'),
    ).not.toBeVisible()
  })

  test('comment draft warns when collapsing comments', async ({ page }) => {
    const account = makeTestAccount('leave_comment')
    await bootstrapSession(page, account)
    await navigateInApp(page, '/community')
    await page.getByRole('button', { name: '글쓰기' }).click()
    await page.locator('#community-title').fill('댓글 이탈 테스트')
    await page.locator('#community-body').fill('본문')
    await page.getByRole('button', { name: '공개 글 올리기' }).click()
    await expect(page).toHaveURL(/\/community\/posts\/\d+/, { timeout: 30_000 })

    await page.getByRole('button', { name: '댓글', exact: true }).click()
    const postIdMatch = page.url().match(/\/posts\/(\d+)/)
    const postId = postIdMatch?.[1]
    expect(postId).toBeTruthy()
    await page.locator(`#comment-body-${postId}`).fill('임시 댓글 초안')
    await page.getByRole('button', { name: '댓글 접기' }).click()
    await expect(page.getByText('저장하지 않은 내용이 사라집니다')).toBeVisible()
    await page.getByRole('button', { name: '계속 작성하기' }).click()
    await expect(page.locator(`#comment-body-${postId}`)).toHaveValue('임시 댓글 초안')
  })
})

test.describe('unsaved leave vs auth flows', () => {
  test('explicit logout still discards drafts', async ({ page }) => {
    const account = makeTestAccount('leave_draft_c')
    await bootstrapSession(page, account)
    await navigateInApp(page, '/mypage')
    await page.locator('#diary-content').fill('로그아웃 폐기 검증')
    await performLogout(page)
    await expect(page).toHaveURL(/\/(\?.*)?$/)
  })
})