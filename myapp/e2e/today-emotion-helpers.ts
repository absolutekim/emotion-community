import { expect, type BrowserContext, type Locator, type Page } from '@playwright/test'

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

function parseTodayEmotionAriaLabel(aria: string | null): string | null {
  if (!aria) {
    return null
  }
  if (aria === '오늘의 감정 없음') {
    return '없음'
  }
  const prefix = '오늘의 감정 '
  if (aria.startsWith(prefix)) {
    return aria.slice(prefix.length)
  }
  return null
}

/** aria-label 기준 감정명(예: 기쁨, 없음) — 목록·상세·마이페이지 비교용 */
export async function readTodayEmotionAriaName(page: Page, root?: Locator): Promise<string | null> {
  const emotionLabel = root
    ? root.getByLabel(/^오늘의 감정 /)
    : page.locator('main').getByLabel(/^오늘의 감정 /).first()
  if ((await emotionLabel.count()) === 0) {
    return null
  }
  const aria = await emotionLabel.getAttribute('aria-label')
  return parseTodayEmotionAriaLabel(aria)
}

export async function saveAnalyzedDiaryForLive(page: Page) {
  await page.goto('/mypage')
  const draft =
    '오늘은 정말 기쁘고 감사한 하루였다. 마음이 따뜻하고 행복했다.'
  await page.locator('#diary-content').fill(draft)
  const saved = page.waitForResponse((response) => {
    const url = response.url()
    return (
      url.includes('/api/diaries') &&
      !url.includes('/api/diaries/today-emotion') &&
      response.request().method() === 'POST'
    )
  })
  await page.getByRole('button', { name: '분석하고 저장' }).click()
  const saveResponse = await saved
  expect(saveResponse.status(), 'create diary HTTP status').toBe(201)
  await expect(page.locator('#diary-content')).toHaveValue('', { timeout: 60_000 })
  const todayEmotionFetch = page.waitForResponse(
    (response) =>
      response.url().includes('/api/diaries/today-emotion') && response.request().method() === 'GET',
  )
  await page.reload()
  const todayEmotionResponse = await todayEmotionFetch
  expect(todayEmotionResponse.ok(), 'today-emotion after diary save').toBeTruthy()
  await expect
    .poll(async () => readTodayEmotionAriaName(page), { timeout: 60_000 })
    .not.toBe('없음')
}

export async function createCommunityPostForLive(page: Page, title: string) {
  await page.goto('/community/posts/new')
  await page.locator('#community-title').fill(title)
  await page.locator('#community-body').fill('라이브 감정 공개 parity 검증용 본문입니다.')
  const create = page.waitForResponse(
    (response) =>
      response.url().includes('/api/community/posts') && response.request().method() === 'POST',
  )
  await page.getByRole('button', { name: '공개 글 올리기' }).click()
  const created = await create
  expect(created.ok()).toBeTruthy()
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