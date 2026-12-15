import { test } from '@playwright/test'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { makeTestAccount, navigateInApp } from './auth-helpers.ts'
import { bootstrapPwTestUserWithAccount, openAccountSettings, setTheme } from './password-change-helpers.ts'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const OUT_DIR = path.join(__dirname, 'password-change-screenshots')

for (const viewport of [
  { width: 390, height: 844, tag: '390' },
  { width: 1280, height: 720, tag: '1280' },
]) {
  for (const theme of ['day', 'night'] as const) {
    test(`account settings ui ${viewport.tag}px ${theme}`, async ({ page }) => {
      await page.setViewportSize(viewport)
      const account = makeTestAccount(`acct_ui_${viewport.tag}_${theme}`)
      await bootstrapPwTestUserWithAccount(page, account)
      await setTheme(page, theme)
      await navigateInApp(page, '/mypage')
      await openAccountSettings(page)
      await page.locator('#account-current-password').fill(' ')
      await page.locator('#account-current-password').fill('')
      await page.screenshot({
        path: path.join(OUT_DIR, `account-settings-${viewport.tag}-${theme}.png`),
        fullPage: true,
      })
    })
  }
}