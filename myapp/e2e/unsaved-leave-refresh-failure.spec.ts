import { expect, test } from '@playwright/test'
import { bootstrapSession, makeTestAccount } from './auth-helpers.ts'

const LEAVE_MSG = '저장하지 않은 내용이 사라집니다'

test.describe('unsaved leave — refresh and save failure', () => {
  test('beforeunload on reload when dirty; dismiss keeps input; clean after revert', async ({
    page,
  }) => {
    const account = makeTestAccount('refresh_dirty')
    await bootstrapSession(page, account)
    await page.goto('/mypage')
    await page.locator('#diary-content').fill('새로고침 검증 본문')

    const dialogPromise = page.waitForEvent('dialog', { timeout: 10_000 })
    void page.reload()
    const dialog = await dialogPromise
    expect(dialog.type()).toBe('beforeunload')
    await dialog.dismiss()
    await expect(page.locator('#diary-content')).toHaveValue('새로고침 검증 본문')

    await page.locator('#diary-content').fill('')
    let sawUnload = false
    page.once('dialog', () => {
      sawUnload = true
    })
    await page.reload()
    await page.waitForLoadState('domcontentloaded')
    expect(sawUnload).toBe(false)
  })

  test('no beforeunload after successful diary save', async ({ page }) => {
    const account = makeTestAccount('refresh_saved')
    await bootstrapSession(page, account)
    await page.goto('/mypage')
    await page.locator('#diary-content').fill('저장 후 새로고침 검증')
    await page.getByRole('button', { name: '분석하고 저장' }).click()
    await expect(page.locator('#diary-content')).toHaveValue('', { timeout: 60_000 })

    let sawUnload = false
    page.once('dialog', () => {
      sawUnload = true
    })
    await page.reload()
    await page.waitForLoadState('domcontentloaded')
    expect(sawUnload).toBe(false)
  })

  test('diary save failure keeps body', async ({ page }) => {
    const account = makeTestAccount('diary_fail')
    await bootstrapSession(page, account)
    await page.goto('/mypage')
    const body = '일기 저장 실패 유지 검증'
    await page.locator('#diary-content').fill(body)

    await page.route('**/api/diaries', async (route) => {
      if (route.request().method() === 'POST') {
        await route.fulfill({ status: 500, contentType: 'application/json', body: '{}' })
        return
      }
      await route.continue()
    })

    await page.getByRole('button', { name: '분석하고 저장' }).click()
    await expect(page.locator('#diary-content')).toHaveValue(body)
    await expect(page.getByText(LEAVE_MSG)).not.toBeVisible()
  })

  test('post compose save failure keeps title, body', async ({ page }) => {
    const account = makeTestAccount('post_fail')
    await bootstrapSession(page, account)
    await page.goto('/community/posts/new')
    const title = '저장 실패 제목'
    const postBody = '저장 실패 본문'
    await page.locator('#community-title').fill(title)
    await page.locator('#community-body').fill(postBody)

    await page.route('**/api/community/posts', async (route) => {
      const url = route.request().url()
      if (route.request().method() === 'POST' && !url.includes('images')) {
        await route.fulfill({ status: 500, contentType: 'application/json', body: '{}' })
        return
      }
      await route.continue()
    })

    await page.getByRole('button', { name: '공개 글 올리기' }).click()
    await expect(page.locator('#community-title')).toHaveValue(title)
    await expect(page.locator('#community-body')).toHaveValue(postBody)
    await expect(page).toHaveURL(/\/community\/posts\/new/)
  })
})