import { expect, type Page } from '@playwright/test'
import { loginViaUi, makeTestAccount, navigateInApp, signupViaUi, waitAuthUiReady } from './auth-helpers.ts'

export async function bootstrapPwTestUser(page: Page, label: string) {
  const account = makeTestAccount(`pw_${label}`)
  await bootstrapPwTestUserWithAccount(page, account)
  return account
}

export async function bootstrapPwTestUserWithAccount(
  page: Page,
  account: ReturnType<typeof makeTestAccount>,
) {
  await signupViaUi(page, account)
  await loginViaUi(page, account)
  return account
}

export async function loginPwTestUser(page: Page, account: ReturnType<typeof makeTestAccount>) {
  await page.goto('/')
  await loginViaUi(page, account)
}

export async function openAccountSettings(page: Page) {
  await navigateInApp(page, '/mypage')
  await page.getByRole('button', { name: '계정 설정' }).click()
  await expect(page.getByRole('heading', { name: '계정 설정' })).toBeVisible()
}

export async function fillPasswordChangeForm(
  page: Page,
  current: string,
  next: string,
  confirm: string,
) {
  await page.locator('#account-current-password').fill(current)
  await page.locator('#account-new-password').fill(next)
  await page.locator('#account-confirm-password').fill(confirm)
}

export async function submitPasswordChange(page: Page) {
  const response = page.waitForResponse(
    (r) => r.url().includes('/api/auth/password') && r.request().method() === 'PATCH',
  )
  await page.getByRole('button', { name: '비밀번호 변경', exact: true }).click()
  return response
}

export async function expectMeStatus(page: Page, status: number) {
  const actual = await page.evaluate(async () => {
    const r = await fetch('/api/auth/me', { credentials: 'include' })
    return r.status
  })
  expect(actual).toBe(status)
}

export async function setTheme(page: Page, mode: 'day' | 'night') {
  const toggle = page.getByRole('button', { name: /테마로 전환/ })
  const isNight = await page.locator('.app-shell').getAttribute('data-theme')
  const wantNight = mode === 'night'
  if ((isNight === 'night') !== wantNight) {
    await toggle.click()
  }
  await expect(page.locator('.app-shell')).toHaveAttribute('data-theme', mode)
}