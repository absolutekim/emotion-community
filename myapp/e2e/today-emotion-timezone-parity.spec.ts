import { expect, test } from '@playwright/test'
import { bootstrapSession, makeTestAccount, waitAuthUiReady } from './auth-helpers.ts'
import {
  createTimezoneContext,
  enableTodayEmotionPublic,
  mockSelfTodayEmotionRoute,
  readHeroTodayEmotionText,
} from './today-emotion-helpers.ts'

/**
 * Mock: 서버(한국 기준) 응답만 표시하고 브라우저 현지 날짜로 재계산하지 않음.
 */
test.describe('today emotion timezone parity (mocked API)', () => {
  test('Seoul and Kuala_Lumpur show the same label for the same mock payload', async ({ browser }) => {
    const seoul = await createTimezoneContext(browser, 'Asia/Seoul')
    const kl = await createTimezoneContext(browser, 'Asia/Kuala_Lumpur')
    const account = makeTestAccount('tz_parity')

    const payload = { todayEmotionPublic: true, authorTodayEmotion: '기쁨' }
    await mockSelfTodayEmotionRoute(seoul, () => payload)
    await mockSelfTodayEmotionRoute(kl, () => payload)

    const seoulPage = await seoul.newPage()
    await bootstrapSession(seoulPage, account)
    await seoulPage.goto('/mypage')
    await enableTodayEmotionPublic(seoulPage)
    await seoulPage.reload()
    await expect(seoulPage.getByLabel(/오늘의 감정 기쁨/)).toBeVisible({ timeout: 20_000 })

    const storage = await seoul.storageState()
    await kl.addCookies(storage.cookies)
    const klPage = await kl.newPage()
    await klPage.goto('/')
    await waitAuthUiReady(klPage)
    await klPage.goto('/mypage')
    await expect(klPage.getByLabel(/오늘의 감정 기쁨/)).toBeVisible({ timeout: 20_000 })

    await seoul.close()
    await kl.close()
  })

  test('different local calendar instants still follow server emotion (mock)', async ({ browser }) => {
    const seoul = await createTimezoneContext(browser, 'Asia/Seoul')
    const kl = await createTimezoneContext(browser, 'Asia/Kuala_Lumpur')
    const account = makeTestAccount('tz_mock_day')

    await seoul.clock.install({ time: new Date('2026-01-02T16:00:00.000Z') })
    await kl.clock.install({ time: new Date('2026-01-02T15:00:00.000Z') })

    const payload = { todayEmotionPublic: true, authorTodayEmotion: '설렘' }
    await mockSelfTodayEmotionRoute(seoul, () => payload)
    await mockSelfTodayEmotionRoute(kl, () => payload)

    const seoulPage = await seoul.newPage()
    const klPage = await kl.newPage()
    await bootstrapSession(seoulPage, account)
    const storage = await seoul.storageState()
    await kl.addCookies(storage.cookies)
    await klPage.goto('/')
    await waitAuthUiReady(klPage)

    await seoulPage.goto('/mypage')
    await klPage.goto('/mypage')
    await enableTodayEmotionPublic(seoulPage)
    await enableTodayEmotionPublic(klPage)
    await seoulPage.reload()
    await klPage.reload()
    const seoulText = await readHeroTodayEmotionText(seoulPage)
    const klText = await readHeroTodayEmotionText(klPage)
    expect(seoulText).toMatch(/설렘/)
    expect(klText).toMatch(/설렘/)

    await seoul.close()
    await kl.close()
  })
})

/**
 * Live 서버: 같은 계정이면 TZ와 무관하게 동일 API 결과(실제 오늘 한국 기준).
 */
test.describe('today emotion timezone parity (live API)', () => {
  test('Seoul and Kuala_Lumpur match after enabling public display', async ({ browser, baseURL }) => {
    test.skip(!baseURL?.startsWith('http'), 'PLAYWRIGHT_BASE_URL required')

    const seoul = await createTimezoneContext(browser, 'Asia/Seoul')
    const account = makeTestAccount('tz_live')

    const seoulPage = await seoul.newPage()
    await bootstrapSession(seoulPage, account)
    await seoulPage.goto('/mypage')
    await enableTodayEmotionPublic(seoulPage)
    const seoulEmotionOk = seoulPage.waitForResponse(
      (response) =>
        response.url().includes('/api/diaries/today-emotion') && response.request().method() === 'GET',
    )
    await seoulPage.reload()
    await expect(seoulPage.locator('.mypage-profile-hero__emotion')).toBeVisible({ timeout: 20_000 })
    const seoulFetch = await seoulEmotionOk
    test.skip(!seoulFetch.ok(), `live stack today-emotion HTTP ${seoulFetch.status()} — rebuild docker api/web from this branch`)
    await expect(seoulPage.getByText('오늘의 감정을 불러올 수 없습니다.')).not.toBeVisible({ timeout: 20_000 })
    const seoulEmotion = await readHeroTodayEmotionText(seoulPage)

    const storage = await seoul.storageState()
    await seoul.close()
    const kl = await browser.newContext({
      timezoneId: 'Asia/Kuala_Lumpur',
      locale: 'ko-KR',
      storageState: storage,
    })
    const klPage = await kl.newPage()
    await klPage.goto('/')
    await waitAuthUiReady(klPage)
    const klEmotionOk = klPage.waitForResponse(
      (response) =>
        response.url().includes('/api/diaries/today-emotion') && response.request().method() === 'GET',
    )
    await klPage.goto('/mypage')
    await expect(klPage.locator('.mypage-profile-hero__emotion')).toBeVisible({ timeout: 20_000 })
    const klFetch = await klEmotionOk
    expect(klFetch.ok(), `today-emotion status ${klFetch.status()}`).toBeTruthy()
    await expect(klPage.getByText('오늘의 감정을 불러올 수 없습니다.')).not.toBeVisible({ timeout: 20_000 })
    const klEmotion = await readHeroTodayEmotionText(klPage)
    expect(seoulEmotion).not.toBe('__error__')
    expect(klEmotion).not.toBe('__error__')
    expect(seoulEmotion).toEqual(klEmotion)

    await kl.close()
  })
})