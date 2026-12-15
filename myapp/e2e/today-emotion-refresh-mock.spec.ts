import { expect, test } from '@playwright/test'
import { bootstrapSession, makeTestAccount } from './auth-helpers.ts'
import {
  enableTodayEmotionPublic,
  mockSelfTodayEmotionRoute,
  readHeroTodayEmotionText,
} from './today-emotion-helpers.ts'

/** KST 2026-01-01 23:59:30 */
const KOREA_EVE = new Date('2026-01-01T14:59:30.000Z')

test.describe('today emotion refresh (mocked API)', () => {
  test.describe.configure({ mode: 'serial' })
  test('after Korea midnight refetch shows empty, not yesterday emotion', async ({ page, context }) => {
    const account = makeTestAccount('tz_midnight')
    let afterKoreaMidnight = false
    await context.route('**/api/diaries/today-emotion', async (route) => {
      const emotion = afterKoreaMidnight ? '' : '슬픔'
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({ todayEmotionPublic: true, authorTodayEmotion: emotion }),
      })
    })

    await bootstrapSession(page, account)
    await page.goto('/mypage')
    await enableTodayEmotionPublic(page)
    await page.reload()
    await expect(page.getByLabel(/오늘의 감정 슬픔/)).toBeVisible()

    afterKoreaMidnight = true
    await page.clock.install({ time: KOREA_EVE })
    await page.clock.fastForward(60_000)
    await page.evaluate(() => document.dispatchEvent(new Event('visibilitychange')))
    await expect(page.getByText('오늘의 감정 · 없음')).toBeVisible({ timeout: 15_000 })
    expect(page.getByLabel(/오늘의 감정 슬픔/)).not.toBeVisible()
  })

  test('API failure shows error UI, not empty diary label', async ({ page, context }) => {
    const account = makeTestAccount('tz_api_err')
    let afterKoreaMidnight = false
    await context.route('**/api/diaries/today-emotion', async (route) => {
      if (!afterKoreaMidnight) {
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({ todayEmotionPublic: true, authorTodayEmotion: '행복' }),
        })
        return
      }
      await route.fulfill({ status: 500, body: '{"message":"fail"}', contentType: 'application/json' })
    })

    await bootstrapSession(page, account)
    await page.goto('/mypage')
    await enableTodayEmotionPublic(page)
    await page.reload()
    await expect(page.getByLabel(/오늘의 감정 행복/)).toBeVisible()

    afterKoreaMidnight = true
    await page.clock.install({ time: KOREA_EVE })
    await page.clock.fastForward(60_000)
    await page.evaluate(() => document.dispatchEvent(new Event('visibilitychange')))
    await expect(page.getByText('오늘의 감정을 불러올 수 없습니다.')).toBeVisible({ timeout: 15_000 })
    await expect(page.getByRole('button', { name: '다시 시도' })).toBeVisible()
    expect(page.getByText('오늘의 감정 · 없음')).not.toBeVisible()
  })

  test('turning public off hides mypage emotion', async ({ page, context }) => {
    const account = makeTestAccount('tz_private')
    await mockSelfTodayEmotionRoute(context, () => ({
      todayEmotionPublic: true,
      authorTodayEmotion: '행복',
    }))

    await bootstrapSession(page, account)
    await page.goto('/mypage')
    await enableTodayEmotionPublic(page)
    await page.reload()
    await expect(page.getByLabel(/오늘의 감정 행복/)).toBeVisible()

    await page.getByRole('button', { name: '프로필 편집' }).click()
    const toggle = page.getByRole('checkbox', { name: /커뮤니티에 오늘의 감정 표시/ })
    const patchOff = page.waitForResponse(
      (response) =>
        response.url().includes('/api/auth/today-emotion-public') && response.request().method() === 'PATCH',
    )
    await toggle.click()
    const offResponse = await patchOff
    expect(offResponse.ok()).toBeTruthy()
    const offBody = (await offResponse.json()) as { todayEmotionPublic?: boolean }
    expect(offBody.todayEmotionPublic).toBe(false)
    await expect(toggle).not.toBeChecked()
    await page.getByRole('button', { name: '닫기' }).click()
    await expect(page.locator('.mypage-profile-hero__emotion .author-today-emotion')).toHaveCount(0)
  })

  test('tab visibility refresh keeps unsaved diary draft without leave dialog', async ({ page, context }) => {
    const account = makeTestAccount('tz_draft')
    await mockSelfTodayEmotionRoute(context, () => ({
      todayEmotionPublic: true,
      authorTodayEmotion: '기쁨',
    }))
    await page.clock.install({ time: KOREA_EVE })

    await bootstrapSession(page, account)
    await page.goto('/mypage')
    await enableTodayEmotionPublic(page)
    await page.reload()
    await expect(page.getByLabel(/오늘의 감정 기쁨/)).toBeVisible()

    const draft = '자정 갱신 중 초안 유지 검증'
    await page.locator('#diary-content').fill(draft)

    const refetch = page.waitForResponse(
      (response) =>
        response.url().includes('/api/diaries/today-emotion') && response.request().method() === 'GET',
    )
    await page.clock.fastForward(60_000)
    await page.evaluate(() => document.dispatchEvent(new Event('visibilitychange')))
    await refetch

    await expect(page.locator('#diary-content')).toHaveValue(draft)
    await expect(page.getByText('저장하지 않은 내용이 사라집니다')).not.toBeVisible()
    await expect(page.locator('.mypage-profile-hero__emotion').getByLabel(/오늘의 감정 기쁨/)).toBeVisible()
  })

  test('stale today-emotion response does not overwrite a newer load', async ({ page, context }) => {
    const account = makeTestAccount('tz_stale')
    let call = 0
    await context.route('**/api/diaries/today-emotion', async (route) => {
      call += 1
      const n = call
      if (n === 1) {
        await new Promise((resolve) => setTimeout(resolve, 800))
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({ todayEmotionPublic: true, authorTodayEmotion: '슬픔' }),
        })
        return
      }
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({ todayEmotionPublic: true, authorTodayEmotion: '기쁨' }),
      })
    })

    await bootstrapSession(page, account)
    await page.goto('/mypage')
    await enableTodayEmotionPublic(page)
    await page.reload()
    await page.evaluate(() => document.dispatchEvent(new Event('visibilitychange')))
    await expect(page.getByLabel(/오늘의 감정 기쁨/)).toBeVisible({ timeout: 20_000 })
    await expect(page.getByLabel(/오늘의 감정 슬픔/)).not.toBeVisible()
  })
})