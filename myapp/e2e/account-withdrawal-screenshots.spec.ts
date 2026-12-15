import { expect, test } from '@playwright/test'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import {
  bootstrapSession,
  createCommunityPostViaUi,
  loginViaUi,
  makeTestAccount,
  navigateInApp,
  signupViaUi,
} from './auth-helpers.ts'
import { setTheme } from './password-change-helpers.ts'
import {
  bootstrapWithdrawUser,
  openWithdrawConfirm,
  submitWithdraw,
  WITHDRAW_PW,
} from './withdraw-helpers.ts'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const OUT_DIR = path.join(__dirname, 'account-withdrawal-screenshots')

type Shot = {
  name: string
  prepare: (page: import('@playwright/test').Page) => Promise<void>
}

for (const viewport of [
  { width: 390, height: 844, tag: '390' },
  { width: 1280, height: 720, tag: '1280' },
]) {
  for (const theme of ['day', 'night'] as const) {
    test(`withdrawal screenshots ${viewport.tag}px ${theme}`, async ({ page }) => {
      test.setTimeout(600_000)
      await page.setViewportSize(viewport)

      const shots: Shot[] = [
        {
          name: '01-account-settings-withdraw-area',
          prepare: async (p) => {
            await bootstrapWithdrawUser(p, `shot_${viewport.tag}_${theme}_1`)
            await setTheme(p, theme)
            await navigateInApp(p, '/mypage')
            await p.getByRole('button', { name: '계정 설정' }).click()
            await expect(p.getByRole('heading', { name: '계정 설정' })).toBeVisible()
            await expect(p.getByRole('button', { name: '회원 탈퇴' })).toBeVisible()
          },
        },
        {
          name: '02-withdraw-confirm',
          prepare: async (p) => {
            await bootstrapWithdrawUser(p, `shot_${viewport.tag}_${theme}_2`)
            await setTheme(p, theme)
            await openWithdrawConfirm(p)
          },
        },
        {
          name: '03-wrong-password',
          prepare: async (p) => {
            await bootstrapWithdrawUser(p, `shot_${viewport.tag}_${theme}_3`)
            await setTheme(p, theme)
            await openWithdrawConfirm(p)
            await submitWithdraw(p, 'wrongpass9')
            await expect(p.getByRole('alert')).toBeVisible()
          },
        },
        {
          name: '04-success-toast',
          prepare: async (p) => {
            await bootstrapWithdrawUser(p, `shot_${viewport.tag}_${theme}_4`)
            await setTheme(p, theme)
            await openWithdrawConfirm(p)
            await submitWithdraw(p, WITHDRAW_PW)
            await expect(p.locator('.app-toast')).toContainText('회원 탈퇴가 완료되었습니다')
            await expect(p.locator('.app-header__auth-inner').getByRole('button', { name: '로그인' })).toBeVisible()
            await expect(p.locator('.app-header__auth-inner').getByRole('button', { name: '로그아웃' })).toHaveCount(0)
            await expect(p.locator('.auth-user')).toHaveCount(0)
          },
        },
        {
          name: '05-withdrawn-post-with-comment',
          prepare: async (p) => {
            const author = makeTestAccount(`shot_wd_author_${viewport.tag}_${theme}`)
            const reader = makeTestAccount(`shot_wd_reader_${viewport.tag}_${theme}`)
            await bootstrapSession(p, { ...author, password: WITHDRAW_PW })
            const postId = await createCommunityPostViaUi(p, '스크린샷용 게시글', '제거될 본문')
            const url = `/community/posts/${postId}`
            await p.context().clearCookies()
            await bootstrapSession(p, { ...reader, password: WITHDRAW_PW })
            await p.goto(url as string)
            await p.getByRole('button', { name: '댓글', exact: true }).click()
            await p.locator(`#comment-body-${postId}`).fill('남는 댓글')
            const commentRes = p.waitForResponse(
              (r) => r.url().includes('/comments') && r.request().method() === 'POST',
            )
            await p.getByRole('button', { name: '댓글 등록' }).click()
            expect((await commentRes).status()).toBe(201)
            await p.context().clearCookies()
            await p.goto('/')
            await loginViaUi(p, { ...author, password: WITHDRAW_PW })
            await openWithdrawConfirm(p)
            await submitWithdraw(p, WITHDRAW_PW)
            await setTheme(p, theme)
            await p.goto(url as string)
            await p.getByRole('button', { name: '댓글', exact: true }).click()
            await expect(p.locator('.author-community-meta__name')).toHaveText('탈퇴한 사용자')
            await expect(p.getByText('남는 댓글')).toBeVisible()
          },
        },
      ]

      for (const shot of shots) {
        await page.context().clearCookies()
        await shot.prepare(page)
        await page.waitForTimeout(500)
        const file = path.join(OUT_DIR, `${viewport.tag}-${theme}-${shot.name}.png`)
        await page.screenshot({ path: file, fullPage: true })
      }
    })
  }
}