import { expect, test } from '@playwright/test'
import {
  bootstrapSession,
  createCommunityPostViaUi,
  loginViaUi,
  makeTestAccount,
  signupViaUi,
} from './auth-helpers.ts'
import {
  bootstrapWithdrawUser,
  expectMeStatus,
  openWithdrawConfirm,
  submitWithdraw,
  WITHDRAW_PW,
} from './withdraw-helpers.ts'

test.describe('account withdrawal multi-session', () => {
  test('anonymizes content and blocks old sessions after resignup', async ({ browser }) => {
    const accountA = makeTestAccount('wd_e2e_a')
    const accountB = makeTestAccount('wd_e2e_b')

    const contextA = await browser.newContext()
    const contextB = await browser.newContext()
    const contextC = await browser.newContext()
    const pageA = await contextA.newPage()
    const pageB = await contextB.newPage()
    const pageC = await contextC.newPage()

    await bootstrapSession(pageA, { ...accountA, password: WITHDRAW_PW })
    await pageB.goto('/')
    await loginViaUi(pageB, { ...accountA, password: WITHDRAW_PW })
    await bootstrapWithdrawUser(pageC, 'b')

    const title = `wd post ${Date.now()}`
    const postId = await createCommunityPostViaUi(pageA, title, 'secret body')
    const postUrl = `/community/posts/${postId}`

    await pageC.goto(postUrl)
    await pageC.getByRole('button', { name: '댓글', exact: true }).click()
    const commentBody = `B comment keep ${Date.now()}`
    await pageC.locator(`#comment-body-${postId}`).fill(commentBody)
    const commentPost = pageC.waitForResponse(
      (r) => r.url().includes('/comments') && r.request().method() === 'POST',
    )
    await pageC.getByRole('button', { name: '댓글 등록' }).click()
    expect((await commentPost).status()).toBe(201)
    await pageA.goto(postUrl)
    await pageA.getByRole('button', { name: '댓글', exact: true }).click()
    await expect(pageA.getByText(commentBody)).toBeVisible({ timeout: 30_000 })

    await openWithdrawConfirm(pageA)
    const bad = await submitWithdraw(pageA, 'wrongpass9')
    expect(bad.status()).toBe(400)
    await expect(pageA.getByRole('alert')).toContainText('현재 비밀번호')
    await expectMeStatus(pageA, 200)

    const ok = await submitWithdraw(pageA, WITHDRAW_PW)
    expect(ok.status()).toBe(204)
    await expect(pageA).toHaveURL(/\/(\?.*)?$/)
    await expect(pageA.locator('.app-toast')).toContainText('회원 탈퇴가 완료되었습니다')
    await expect(pageA.locator('.app-header__auth-inner').getByRole('button', { name: '로그인' })).toBeVisible()
    await expect(pageA.locator('.app-header__auth-inner').getByRole('button', { name: '로그아웃' })).toHaveCount(0)
    await expectMeStatus(pageA, 401)
    await expectMeStatus(pageB, 401)
    await expectMeStatus(pageC, 200)

    await pageB.goto('/')
    await pageB.locator('.app-header__auth-inner').getByRole('button', { name: '로그인' }).click()
    await pageB.locator('#auth-login-id').fill(accountA.loginId)
    await pageB.locator('#auth-login-password').fill(WITHDRAW_PW)
    await pageB.locator('form.auth-panel').getByRole('button', { name: '로그인', exact: true }).click()
    await expect(pageB.getByText('아이디 또는 비밀번호가 올바르지 않습니다.')).toBeVisible()

    await signupViaUi(pageA, { ...accountA, password: WITHDRAW_PW })
    await loginViaUi(pageA, { ...accountA, password: WITHDRAW_PW })
    await expectMeStatus(pageA, 200)
    await expectMeStatus(pageB, 401)

    await pageC.goto(postUrl)
    await pageC.getByRole('button', { name: '댓글', exact: true }).click()
    await expect(pageC.getByText('탈퇴한 사용자', { exact: true })).toBeVisible()
    await expect(pageC.getByText('secret body')).toHaveCount(0)
    await expect(pageC.getByText(commentBody)).toBeVisible()

    await contextA.close()
    await contextB.close()
    await contextC.close()
  })
})