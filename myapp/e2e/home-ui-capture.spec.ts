import fs from 'node:fs'
import path from 'node:path'
import { expect, test } from '@playwright/test'
import { loginViaUi, makeTestAccount, navigateInApp, signupViaUi, waitAuthUiReady } from './auth-helpers.ts'

const VARIANT = process.env.HOME_UI_VARIANT === 'after' ? 'after' : 'before'
const OUT_DIR = path.resolve(import.meta.dirname, `../e2e-artifacts/home-ui-compare/${VARIANT}`)

async function ensureTheme(page: import('@playwright/test').Page, mode: 'day' | 'night') {
  const shell = page.locator('.app-shell')
  const current = await shell.getAttribute('data-theme')
  if (mode === 'day' && current !== 'day') {
    await page.getByRole('button', { name: '낮 테마로 전환' }).click()
  }
  if (mode === 'night' && current !== 'night') {
    await page.getByRole('button', { name: '밤 테마로 전환' }).click()
  }
  await expect(shell).toHaveAttribute('data-theme', mode)
}

async function alignHomeTop(page: import('@playwright/test').Page) {
  await page.evaluate(() => window.scrollTo(0, 0))
  await page.waitForTimeout(150)
}

test.describe(`home UI captures (${VARIANT})`, () => {
  test.beforeAll(() => {
    fs.mkdirSync(OUT_DIR, { recursive: true })
  })

  for (const shot of [
    { file: '1280-day-guest.png', w: 1280, h: 900, theme: 'day' as const, auth: 'guest' as const },
    { file: '390-day-guest.png', w: 390, h: 844, theme: 'day' as const, auth: 'guest' as const },
    { file: '1280-night-guest.png', w: 1280, h: 900, theme: 'night' as const, auth: 'guest' as const },
    { file: '390-night-guest.png', w: 390, h: 844, theme: 'night' as const, auth: 'guest' as const },
    { file: '1280-day-logged-in.png', w: 1280, h: 900, theme: 'day' as const, auth: 'login' as const },
    { file: '390-day-logged-in.png', w: 390, h: 844, theme: 'day' as const, auth: 'login' as const },
  ]) {
    test(`${shot.file}`, async ({ page }) => {
      await page.setViewportSize({ width: shot.w, height: shot.h })
      if (shot.auth === 'login') {
        const account = makeTestAccount(`home_${VARIANT}_${shot.w}`)
        await signupViaUi(page, account)
        await loginViaUi(page, account)
      } else {
        await page.goto('/', { waitUntil: 'domcontentloaded' })
        await waitAuthUiReady(page)
      }
      const homeHeading =
        VARIANT === 'before' ? '어디로 갈까요?' : /일기로 대표 감정을\s*확인해요/
      if (shot.auth === 'login') {
        await page.goto('/', { waitUntil: 'domcontentloaded' })
        await waitAuthUiReady(page)
      }
      await expect(page.getByRole('heading', { name: homeHeading })).toBeVisible()
      await ensureTheme(page, shot.theme)
      await alignHomeTop(page)
      expect(await page.evaluate(() => window.scrollY), `${shot.file}: first-entry scroll`).toBe(0)
      await page.screenshot({ path: path.join(OUT_DIR, shot.file), fullPage: false })
    })
  }

  test('guest primary CTA opens mypage compose', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 })
    await page.goto('/')
    await waitAuthUiReady(page)
    const primary = page.getByRole('link', {
      name: VARIANT === 'before' ? '일기 쓰기' : /^(대표 감정 체험하기|일기 쓰기)$/,
    })
    await primary.click()
    await expect(page).toHaveURL(/\/mypage/)
    await expect(page.getByRole('heading', { name: '일기 쓰기' })).toBeVisible()
    if (VARIANT === 'after') {
      await expect(page.getByRole('button', { name: '대표 감정 확인' })).toBeVisible()
    }
  })

  test('community secondary link opens community list', async ({ page }) => {
    await page.setViewportSize({ width: 1280, height: 900 })
    await page.goto('/')
    await waitAuthUiReady(page)
    const communityLink =
      VARIANT === 'before'
        ? page.getByRole('link', { name: '게시글 둘러보기' })
        : page.getByRole('link', { name: '커뮤니티 둘러보기' })
    await communityLink.click()
    await expect(page).toHaveURL(/\/community/)
    await expect(page.getByRole('heading', { name: '커뮤니티', level: 1 })).toBeVisible()
  })

  test('logged-in home 일기 쓰기 opens mypage and 분석하고 저장', async ({ page }) => {
    test.skip(VARIANT === 'before', 'after home only')
    const account = makeTestAccount('home_login_flow')
    await page.setViewportSize({ width: 1280, height: 900 })
    await signupViaUi(page, account)
    await loginViaUi(page, account)
    await page.goto('/', { waitUntil: 'domcontentloaded' })
    await waitAuthUiReady(page)
    await page.getByRole('link', { name: '일기 쓰기' }).click()
    await expect(page).toHaveURL(/\/mypage/)
    await expect(page.getByRole('heading', { name: '일기 쓰기' })).toBeVisible()
    const draft =
      '오늘은 정말 기쁘고 감사한 하루였다. 친구와 함께 시간을 보내며 마음이 따뜻해졌다.'
    await page.getByLabel(/일기 내용/).fill(draft)
    const saveResponse = page.waitForResponse(
      (response) =>
        response.url().includes('/api/diaries') && response.request().method() === 'POST',
    )
    await page.getByRole('button', { name: '분석하고 저장' }).click()
    const response = await saveResponse
    expect(response.status()).toBe(201)
    await expect(page.locator('.mypage-compose__result .emotion-motion-card')).toBeVisible({
      timeout: 30_000,
    })
  })

  test('390px viewport shows hero intro and primary CTA', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 })
    await page.goto('/')
    await waitAuthUiReady(page)
    await ensureTheme(page, 'day')
    const heroTitle = page.getByRole('heading', { level: 1 })
    const primary = page.getByRole('link', {
      name: VARIANT === 'before' ? '일기 쓰기' : '대표 감정 체험하기',
    })
    await expect(heroTitle).toBeVisible()
    await expect(primary).toBeVisible()
    const inView = await primary.evaluate((el) => {
      const rect = el.getBoundingClientRect()
      return rect.top >= 0 && rect.bottom <= window.innerHeight
    })
    expect(inView, 'primary CTA should fit in first viewport with intro').toBeTruthy()
  })
})