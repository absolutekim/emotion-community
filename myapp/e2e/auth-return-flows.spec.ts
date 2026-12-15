import { expect, test } from '@playwright/test'
import {
  bootstrapSession,
  loginViaUi,
  makeTestAccount,
  navigateInApp,
  performLogout,
  waitAuthUiReady,
} from './auth-helpers.ts'

test.describe('login return navigation flows', () => {
  test('cancelled compose login does not redirect later from home', async ({ page }) => {
    await page.goto('/community/posts/new')
    await waitAuthUiReady(page)
    await page.locator('.auth-panel').getByRole('button', { name: '닫기' }).click()
    await navigateInApp(page, '/')

    const account = makeTestAccount('ret_home')
    await bootstrapSession(page, account)
    await expect(page).toHaveURL(/\/(\?.*)?$/)
  })

  test('guest compose login lands on compose after signup', async ({ page }) => {
    const account = makeTestAccount('ret_compose')
    await page.goto('/community/posts/new')
    await waitAuthUiReady(page)
    await signupAndLoginFromGuestCompose(page, account)
    await expect(page).toHaveURL(/\/community\/posts\/new/)
  })

  test('logout clears a stale returnTo', async ({ page }) => {
    await page.goto('/community/posts/new')
    await waitAuthUiReady(page)
    const account = makeTestAccount('ret_logout')
    await bootstrapSession(page, account)
    await performLogout(page)
    await navigateInApp(page, '/')
    await loginViaUi(page, account)
    await expect(page).toHaveURL(/\/(\?.*)?$/)
  })
})

async function signupAndLoginFromGuestCompose(
  page: import('@playwright/test').Page,
  account: import('./auth-helpers.ts').TestAccount,
) {
  const authInner = page.locator('.app-header__auth-inner')
  await authInner.getByRole('button', { name: '회원가입' }).click()
  const signupPanel = page.locator('form.auth-panel').filter({
    has: page.getByRole('heading', { name: '회원가입' }),
  })
  await signupPanel.locator('#auth-signup-id').fill(account.loginId)
  await signupPanel.locator('#auth-signup-password').fill(account.password)
  await signupPanel.locator('#auth-signup-nickname').fill(account.nickname)
  await signupPanel.getByRole('button', { name: '가입하기' }).click()
  await loginViaUi(page, account)
}