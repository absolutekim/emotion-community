import { expect, test } from '@playwright/test'
import { bootstrapSession, makeTestAccount } from './auth-helpers.ts'

test.describe('routing and read errors', () => {
  test('not found and retry controls fit narrow and wide viewports', async ({ page, context }) => {
    let blockListSuccess = true
    await context.route('**/api/community/posts?**', async (route) => {
      if (blockListSuccess) {
        await route.fulfill({ status: 500, body: '{}' })
        return
      }
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          items: [],
          hasMore: false,
          page: 1,
          pageSize: 20,
          totalCount: 0,
          totalPages: 0,
        }),
      })
    })
    for (const width of [390, 1280] as const) {
      await page.setViewportSize({ width, height: 800 })
      await page.goto('/missing-route')
      await expect(page.getByRole('link', { name: '홈으로' })).toBeVisible()
      await page.goto('/community')
      await expect(page.getByRole('button', { name: '다시 시도' })).toBeVisible()
    }
  })

  test('unknown path shows not found with home link', async ({ page }) => {
    await page.goto('/no-such-page')
    await expect(page.getByRole('heading', { name: '페이지를 찾을 수 없습니다' })).toBeVisible()
    await page.getByRole('link', { name: '홈으로' }).click()
    await expect(page).toHaveURL(/\/$/)
  })

  test('missing community post shows not found and list link preserves returnPage', async ({ page }) => {
    await page.goto('/community/posts/999999999?returnPage=3')
    await expect(page.getByRole('heading', { name: '게시글을 찾을 수 없습니다' })).toBeVisible()
    await expect(page.getByRole('region', { name: '게시글을 찾을 수 없습니다' }).getByRole('link')).toHaveAttribute(
      'href',
      '/community?page=3',
    )
  })

  test('community list retry succeeds after mocked failure', async ({ page, context }) => {
    let blockListSuccess = true
    await context.route('**/api/community/posts?**', async (route) => {
        if (blockListSuccess) {
          await route.fulfill({ status: 500, body: '{}' })
          return
        }
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({
            items: [],
            hasMore: false,
            page: 1,
            pageSize: 20,
            totalCount: 0,
            totalPages: 0,
          }),
        })
    })
    await page.goto('/community')
    await expect(page.getByText('공개 글 목록을 불러올 수 없습니다.')).toBeVisible()
    blockListSuccess = false
    await page.getByRole('button', { name: '다시 시도' }).click()
    await expect(page.getByText('아직 공개 글이 없습니다.')).toBeVisible({ timeout: 15_000 })
  })

  test('post detail read retry after server error', async ({ page, context }) => {
    const mockPostId = 42424242
    const mockPostBody = {
      id: mockPostId,
      title: 'retry test',
      body: 'body',
      authorUserId: 1,
      authorDisplayName: 'x',
      authorTodayEmotion: null,
      createdAt: new Date().toISOString(),
      recommendCount: 0,
      recommendedByMe: false,
      imageViewUrl: null,
    }
    let blockPostSuccess = false
    await context.route(`**/api/community/posts/${mockPostId}`, async (route) => {
      if (route.request().method() !== 'GET') {
        await route.fallback()
        return
      }
      if (blockPostSuccess) {
        await route.fulfill({ status: 503, body: '{}' })
        return
      }
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify(mockPostBody),
      })
    })
    await page.goto(`/community/posts/${mockPostId}`)
    await expect(page.getByRole('heading', { name: 'retry test' })).toBeVisible()
    blockPostSuccess = true
    await page.reload()
    await expect(page.getByText('게시글을 불러올 수 없습니다')).toBeVisible()
    blockPostSuccess = false
    await page.getByRole('button', { name: '다시 시도' }).click()
    await expect(page.getByRole('heading', { name: 'retry test' })).toBeVisible({ timeout: 15_000 })
  })
})