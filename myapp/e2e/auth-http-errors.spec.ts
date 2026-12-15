import { expect, test } from '@playwright/test'
import {
  bootstrapSession,
  expectMeAuthenticated,
  makeTestAccount,
  navigateInApp,
  performLogout,
} from './auth-helpers.ts'

test.describe('HTTP and auth misclassification guards', () => {
  test('does not logout on generic 403, 500, or /me outage', async ({ page }) => {
    const account = makeTestAccount('http_guard')
    await bootstrapSession(page, account)
    await navigateInApp(page, '/mypage')

    await page.route('**/api/diaries', async (route) => {
      if (route.request().method() === 'POST') {
        await route.fulfill({ status: 403, body: '{"message":"Forbidden"}' })
        return
      }
      await route.continue()
    })
    await page.locator('#diary-content').fill('403 테스트')
    await page.getByRole('button', { name: '분석하고 저장' }).click()
    await expect(page.locator('.app-header__auth-inner').getByRole('button', { name: '로그아웃' })).toBeVisible()
    await expect(page.locator('.app-toast')).toHaveCount(0)
    await page.unroute('**/api/diaries')

    await page.route('**/api/diaries', async (route) => {
      if (route.request().method() === 'POST') {
        await route.fulfill({ status: 500, body: '{}' })
        return
      }
      await route.continue()
    })
    await page.locator('#diary-content').fill('500 테스트')
    await page.getByRole('button', { name: '분석하고 저장' }).click()
    await expect(page.locator('.app-header__auth-inner').getByRole('button', { name: '로그아웃' })).toBeVisible()
    await page.unroute('**/api/diaries')

    await page.locator('#diary-content').fill('네트워크 테스트')
    await page.route('**/api/diaries', (route) => route.abort('failed'))
    await page.getByRole('button', { name: '분석하고 저장' }).click()
    await expect(page.locator('.app-header__auth-inner').getByRole('button', { name: '로그아웃' })).toBeVisible()
    await page.unroute('**/api/diaries')

    await page.route('**/api/auth/me', async (route) => {
      await route.fulfill({ status: 500, body: '{}' })
    })
    await page.reload()
    await expect(page.getByText('인증 서버에 연결할 수 없습니다.')).toBeVisible()
    await page.unroute('**/api/auth/me')
    await expectMeAuthenticated(page)
  })

  test('login failure 401 does not show session-expired toast', async ({ page }) => {
    await page.goto('/')
    await page.locator('.app-header__auth-inner').getByRole('button', { name: '로그인' }).click()
    await page.locator('#auth-login-id').fill('no_such_user_401')
    await page.locator('#auth-login-password').fill('wrongpass99')
    await page.locator('form.auth-panel').getByRole('button', { name: '로그인', exact: true }).click()
    await expect(page.getByText('아이디 또는 비밀번호가 올바르지 않습니다.')).toBeVisible()
    await expect(page.locator('.app-toast')).toHaveCount(0)
  })

  test('ignores delayed API responses from a previous user', async ({ page }) => {
    const accountA = makeTestAccount('http_stale_a')
    const accountB = makeTestAccount('http_stale_b')
    await bootstrapSession(page, accountA)
    await navigateInApp(page, '/mypage')
    await page.locator('#diary-content').fill('이전 사용자 지연 응답')

    await page.route('**/api/diaries', async (route) => {
      if (route.request().method() === 'GET' && route.request().url().includes('page=')) {
        await new Promise((r) => setTimeout(r, 2_500))
      }
      await route.continue()
    })

    await performLogout(page)
    await bootstrapSession(page, accountB)
    await navigateInApp(page, '/mypage')
    await expect(page.locator('#diary-content')).toHaveValue('')
    await page.unroute('**/api/diaries')
  })

  test('deduplicates concurrent protected 401 handling', async ({ page }) => {
    const account = makeTestAccount('http_dup401')
    await bootstrapSession(page, account)
    let hits = 0
    await page.route('**/api/diaries**', async (route) => {
      hits += 1
      await route.fulfill({ status: 401, body: '{}' })
    })
    await navigateInApp(page, '/mypage')
    await page.evaluate(async () => {
      await Promise.all([
        fetch('/api/diaries', { credentials: 'include' }),
        fetch('/api/diaries?page=1', { credentials: 'include' }),
      ])
    })
    await expect.poll(() => hits).toBeGreaterThan(0)
    await expect(page.locator('.app-toast')).toHaveCount(1)
  })
})