import { expect, type BrowserContext, type Page } from '@playwright/test'

export type TodayEmotionApiPayload = {
  todayEmotionPublic: boolean
  authorTodayEmotion: string | null
}

export async function createTimezoneContext(
  browser: import('@playwright/test').Browser,
  timeZoneId: string,
) {
  return browser.newContext({ timezoneId: timeZoneId, locale: 'ko-KR' })
}

export async function enableTodayEmotionPublic(page: Page) {
  await page.getByRole('button', { name: '프로필 편집' }).click()
  await expect(page.getByRole('heading', { name: '프로필 편집' })).toBeVisible()
  const toggle = page.getByRole('checkbox', { name: /커뮤니티에 오늘의 감정 표시/ })
  if (!(await toggle.isChecked())) {
    const patch = page.waitForResponse(
      (response) =>
        response.url().includes('/api/auth/today-emotion-public') && response.request().method() === 'PATCH',
    )
    await toggle.click()
    await patch
  }
  await page.getByRole('button', { name: '닫기' }).click()
}

export async function readHeroTodayEmotionText(page: Page): Promise<string | null> {
  const hero = page.locator('.mypage-profile-hero__emotion')
  if (await hero.getByText('오늘의 감정을 불러올 수 없습니다.').isVisible()) {
    return '__error__'
  }
  if (await hero.getByText('오늘의 감정 불러오는 중').isVisible()) {
    return '__loading__'
  }
  const line = hero.locator('.author-today-emotion')
  if ((await line.count()) === 0) {
    return null
  }
  return (await line.textContent())?.trim() ?? ''
}

export function mockSelfTodayEmotionRoute(
  context: BrowserContext,
  handler: (requestCount: { n: number }) => TodayEmotionApiPayload | Promise<TodayEmotionApiPayload>,
) {
  const counter = { n: 0 }
  return context.route('**/api/diaries/today-emotion', async (route) => {
    counter.n += 1
    const body = await handler(counter)
    await route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify(body),
    })
  })
}