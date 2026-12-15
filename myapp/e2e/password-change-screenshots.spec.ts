import { expect, test } from '@playwright/test'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { makeTestAccount } from './auth-helpers.ts'
import {
  bootstrapPwTestUserWithAccount,
  fillPasswordChangeForm,
  openAccountSettings,
  setTheme,
  submitPasswordChange,
} from './password-change-helpers.ts'
import { navigateInApp } from './auth-helpers.ts'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const OUT_DIR = path.join(__dirname, 'password-change-screenshots')

const OLD_PW = 'testpass12'
const NEW_PW = 'newpass99!'

type Shot = {
  name: string
  prepare: (page: import('@playwright/test').Page) => Promise<void>
}

for (const viewport of [
  { width: 390, height: 844, tag: '390' },
  { width: 1280, height: 720, tag: '1280' },
]) {
  for (const theme of ['day', 'night'] as const) {
    test(`screenshots ${viewport.tag}px ${theme}`, async ({ page }) => {
      test.setTimeout(180_000)
      await page.setViewportSize(viewport)
      const account = makeTestAccount(`shot_${viewport.tag}_${theme}`)
      await bootstrapPwTestUserWithAccount(page, account)
      await setTheme(page, theme)
      await navigateInApp(page, '/mypage')
      await page.waitForLoadState('domcontentloaded')

      const shots: Shot[] = [
        {
          name: '01-mypage-account-button',
          prepare: async () => {},
        },
        {
          name: '02-account-settings-dialog',
          prepare: async (p) => {
            await openAccountSettings(p)
          },
        },
        {
          name: '03-wrong-current-password',
          prepare: async (p) => {
            await openAccountSettings(p)
            await fillPasswordChangeForm(p, 'badpass99', NEW_PW, NEW_PW)
            await submitPasswordChange(p)
            await expect(p.getByRole('alert')).toBeVisible()
          },
        },
        {
          name: '04-confirm-mismatch',
          prepare: async (p) => {
            await openAccountSettings(p)
            await fillPasswordChangeForm(p, OLD_PW, NEW_PW, 'mismatch99')
            await submitPasswordChange(p)
            await expect(p.getByRole('alert')).toBeVisible()
          },
        },
        {
          name: '05-success-toast',
          prepare: async (p) => {
            await openAccountSettings(p)
            await fillPasswordChangeForm(p, OLD_PW, NEW_PW, NEW_PW)
            await submitPasswordChange(p)
            await expect(p.locator('.app-toast')).toBeVisible()
          },
        },
      ]

      for (const shot of shots) {
        await page.context().clearCookies()
        const freshAccount = makeTestAccount(`shot_${viewport.tag}_${theme}_${shot.name}`)
        await bootstrapPwTestUserWithAccount(page, freshAccount)
        await setTheme(page, theme)
        await navigateInApp(page, '/mypage')
        await shot.prepare(page)
        await page.waitForTimeout(400)
        const file = path.join(OUT_DIR, `${viewport.tag}-${theme}-${shot.name}.png`)
        await page.screenshot({ path: file, fullPage: true })
      }
    })
  }
}