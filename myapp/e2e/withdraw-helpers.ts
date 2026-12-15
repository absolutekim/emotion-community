import { expect, type Page } from '@playwright/test'
import { bootstrapSession, makeTestAccount } from './auth-helpers.ts'
import { expectMeStatus, openAccountSettings } from './password-change-helpers.ts'

export const WITHDRAW_PW = 'testpass12'

export async function bootstrapWithdrawUser(page: Page, label: string) {
  const account = makeTestAccount(`wd_${label}`)
  await bootstrapSession(page, { ...account, password: WITHDRAW_PW })
  return account
}

export async function openWithdrawConfirm(page: Page) {
  await openAccountSettings(page)
  await page.getByRole('button', { name: '회원 탈퇴' }).click()
  await expect(page.getByRole('heading', { name: '회원 탈퇴' })).toBeVisible()
}

export async function submitWithdraw(page: Page, password: string) {
  await page.getByRole('checkbox').check()
  await page.locator('#account-withdraw-password').fill(password)
  const response = page.waitForResponse(
    (r) => r.url().includes('/api/auth/withdraw') && r.request().method() === 'POST',
  )
  await page.getByRole('button', { name: '회원 탈퇴', exact: true }).click()
  return response
}

export { expectMeStatus }