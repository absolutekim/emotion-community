import { expect, test } from '@playwright/test'
import { loginViaUi, makeTestAccount } from './auth-helpers.ts'
import {
  bootstrapPwTestUserWithAccount,
  expectMeStatus,
  fillPasswordChangeForm,
  loginPwTestUser,
  openAccountSettings,
  submitPasswordChange,
} from './password-change-helpers.ts'

const OLD_PW = 'testpass12'
const NEW_PW = 'newpass99!'

test.describe('password change multi-session', () => {
  test('invalidates all sessions for user A only', async ({ browser }) => {
    const account = makeTestAccount('pw_multi')
    const accountB = makeTestAccount('pw_multi_b')

    const contextA = await browser.newContext()
    const contextB = await browser.newContext()
    const contextC = await browser.newContext()
    const pageA = await contextA.newPage()
    const pageB = await contextB.newPage()
    const pageC = await contextC.newPage()

    await bootstrapPwTestUserWithAccount(pageA, account)
    await loginPwTestUser(pageB, account)
    await bootstrapPwTestUserWithAccount(pageC, accountB)

    await openAccountSettings(pageA)
    await fillPasswordChangeForm(pageA, OLD_PW, NEW_PW, NEW_PW)
    const changeRes = await submitPasswordChange(pageA)
    expect(changeRes.status()).toBe(204)

    await expect(pageA).toHaveURL(/\/(\?.*)?$/)
    await expect(pageA.locator('.app-toast')).toContainText('비밀번호가 변경되었습니다')
    await expectMeStatus(pageA, 401)
    await expectMeStatus(pageB, 401)
    await expectMeStatus(pageC, 200)

    await pageB.goto('/mypage')
    await expect(pageB.locator('.account-settings')).toHaveCount(0)

    const loginPage = await contextA.newPage()
    await loginPage.goto('/')
    await loginPage.locator('.app-header__auth-inner').getByRole('button', { name: '로그인' }).click()
    await loginPage.locator('#auth-login-id').fill(account.loginId)
    await loginPage.locator('#auth-login-password').fill(OLD_PW)
    await loginPage.locator('form.auth-panel').getByRole('button', { name: '로그인', exact: true }).click()
    await expect(loginPage.getByText('아이디 또는 비밀번호가 올바르지 않습니다.')).toBeVisible()

    await loginViaUi(loginPage, { ...account, password: NEW_PW })
    await expectMeStatus(loginPage, 200)

    await contextA.close()
    await contextB.close()
    await contextC.close()
  })
})

test.describe('password change form validation', () => {
  test('wrong current password does not end session', async ({ page }) => {
    const account = makeTestAccount('form_wrong')
    await bootstrapPwTestUserWithAccount(page, account)
    await openAccountSettings(page)
    await fillPasswordChangeForm(page, 'wrongpass9', NEW_PW, NEW_PW)
    const res = await submitPasswordChange(page)
    expect(res.status()).toBe(400)
    await expect(page.getByRole('alert')).toContainText('현재 비밀번호가 올바르지 않습니다')
    await expectMeStatus(page, 200)
  })

  test('confirm mismatch and modal clear on close', async ({ page }) => {
    const account = makeTestAccount('form_mismatch')
    await bootstrapPwTestUserWithAccount(page, account)
    await openAccountSettings(page)
    await fillPasswordChangeForm(page, OLD_PW, NEW_PW, 'otherpass9')
    await submitPasswordChange(page)
    await expect(page.getByRole('alert')).toContainText('새 비밀번호가 일치하지 않습니다')
    await page.getByRole('button', { name: '닫기' }).click()
    await openAccountSettings(page)
    await expect(page.locator('#account-current-password')).toHaveValue('')
  })
})