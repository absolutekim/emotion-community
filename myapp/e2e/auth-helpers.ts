import { expect, type Page, type Response } from '@playwright/test'

export type TestAccount = {
  loginId: string
  password: string
  nickname: string
}

export async function waitAuthUiReady(page: Page) {
  await page
    .locator('.app-header__auth-inner')
    .getByRole('button', { name: /^(로그인|로그아웃|회원가입)$/ })
    .first()
    .waitFor({ timeout: 20_000 })
}

export function makeTestAccount(label: string): TestAccount {
  const stamp = Date.now()
  const rand = Math.floor(Math.random() * 1_000_000_000)
  const slug = label.replace(/[^a-z0-9]+/gi, '_').slice(0, 24)
  return {
    loginId: `logout_pw_${slug}_${stamp}_${rand}`.slice(0, 64),
    password: 'testpass12',
    nickname: 'PW검증',
  }
}

export async function signupViaUi(page: Page, account: TestAccount) {
  await page.goto('/')
  await waitAuthUiReady(page)
  await page.locator('.app-header__auth-inner').getByRole('button', { name: '회원가입' }).click()
  await page.locator('#auth-signup-id').fill(account.loginId)
  await page.locator('#auth-signup-password').fill(account.password)
  await page.locator('#auth-signup-nickname').fill(account.nickname)
  const signupResponse = page.waitForResponse(
    (response) =>
      response.url().includes('/api/auth/signup') && response.request().method() === 'POST',
  )
  await page.locator('form.auth-panel').getByRole('button', { name: '가입하기' }).click()
  const response = await signupResponse
  expect(response.status()).toBe(201)
}

export async function loginViaUi(page: Page, account: TestAccount) {
  await waitAuthUiReady(page)
  const loginPanel = page.locator('form.auth-panel').filter({
    has: page.getByRole('heading', { name: '로그인' }),
  })
  if (!(await loginPanel.isVisible())) {
    await page.locator('.app-header__auth-inner').getByRole('button', { name: '로그인' }).click()
    await expect(loginPanel).toBeVisible()
  }
  await loginPanel.locator('#auth-login-id').fill(account.loginId)
  await loginPanel.locator('#auth-login-password').fill(account.password)
  const loginResponse = page.waitForResponse(
    (response) =>
      response.url().includes('/api/auth/login') && response.request().method() === 'POST',
  )
  await loginPanel.getByRole('button', { name: '로그인', exact: true }).click()
  const response = await loginResponse
  expect(response.status()).toBe(200)
  await expect(page.locator('.app-header__auth-inner').getByRole('button', { name: '로그아웃' })).toBeVisible()
  await expectMeAuthenticated(page)
}

export async function openProfileEditDialog(page: Page) {
  await page.getByRole('button', { name: '프로필 편집' }).click()
  await expect(page.getByRole('heading', { name: '프로필 편집' })).toBeVisible()
}

export async function bootstrapSession(page: Page, account: TestAccount) {
  await signupViaUi(page, account)
  await loginViaUi(page, account)
}

export type NavigateInAppOptions = {
  /** When false, does not auto-click 나가기 — use for tests that assert the leave dialog itself. */
  confirmLeave?: boolean
}

export async function navigateInApp(
  page: Page,
  path: string,
  options: NavigateInAppOptions = {},
) {
  const confirmLeave = options.confirmLeave ?? true
  const menu = page.getByRole('navigation', { name: '주요 메뉴' })
  if (path === '/') {
    await menu.getByRole('link', { name: '홈' }).click()
    if (confirmLeave) await confirmUnsavedLeaveIfOpen(page)
    await expect(
      page.getByRole('heading', { name: /일기로 대표 감정을\s*확인해요/ }),
    ).toBeVisible()
    return
  }
  if (path === '/mypage') {
    await menu.getByRole('link', { name: '마이페이지' }).click()
    if (confirmLeave) await confirmUnsavedLeaveIfOpen(page)
    await expect(page.getByRole('heading', { name: '일기 쓰기' })).toBeVisible()
    return
  }
  if (path === '/community') {
    await menu.getByRole('link', { name: '커뮤니티' }).click()
    if (confirmLeave) await confirmUnsavedLeaveIfOpen(page)
    await expect(page.getByRole('heading', { name: '커뮤니티' })).toBeVisible({ timeout: 30_000 })
    await expect(page.getByRole('button', { name: '글쓰기' })).toBeVisible({ timeout: 30_000 })
    return
  }
  if (path === '/community/posts/new') {
    await navigateInApp(page, '/community', options)
    await page.getByRole('button', { name: '글쓰기' }).click()
    if (confirmLeave) await confirmUnsavedLeaveIfOpen(page)
    await expect(page.getByRole('heading', { name: '글 쓰기' })).toBeVisible()
    return
  }
  throw new Error(`unsupported path: ${path}`)
}

function isCommunityPostsListGet(response: Response) {
  if (response.request().method() !== 'GET') {
    return false
  }
  try {
    const url = new URL(response.url())
    if (!url.pathname.endsWith('/api/community/posts')) {
      return false
    }
    return true
  } catch {
    return false
  }
}

async function awaitCommunityListResponse(page: Page) {
  const waitOkList = () =>
    page.waitForResponse(
      (response) => isCommunityPostsListGet(response) && response.status() === 200,
      { timeout: 45_000 },
    )

  let listResponsePromise = waitOkList()
  await page.goto('/community')
  await waitAuthUiReady(page)
  await expect(page.getByRole('heading', { name: '커뮤니티' })).toBeVisible()
  try {
    return await listResponsePromise
  } catch {
    listResponsePromise = waitOkList()
    await page.reload()
    return await listResponsePromise
  } finally {
    await expect(page.locator('.community-board')).toHaveAttribute('aria-busy', 'false', {
      timeout: 30_000,
    })
  }
}

export async function waitForCommunityListLoaded(page: Page) {
  return awaitCommunityListResponse(page)
}

export function communityPostListRow(page: Page, postId: number) {
  return page.locator(`a.community-list-row[href*="/community/posts/${postId}"]`)
}

export async function openCommunityPostFromList(page: Page, postId: number, title: string) {
  const listResponse = await waitForCommunityListLoaded(page)
  const body = (await listResponse.json()) as { items: { id: number; title: string }[] }
  expect(body.items.some((item) => item.id === postId)).toBe(true)

  const row = communityPostListRow(page, postId)
  await expect(row).toBeVisible()
  await expect(row.locator('.community-list-row__title')).toHaveText(title)
  await row.click()
  await expect(page).toHaveURL(new RegExp(`/community/posts/${postId}(?:$|[?#])`))
}

export async function createCommunityPostViaUi(page: Page, title: string, body: string) {
  await navigateInApp(page, '/community/posts/new')
  await page.locator('#community-title').fill(title)
  await page.locator('#community-body').fill(body)
  const createResponse = page.waitForResponse(
    (response) =>
      response.url().includes('/api/community/posts') &&
      response.request().method() === 'POST' &&
      !response.url().includes('images'),
  )
  await page.getByRole('button', { name: '공개 글 올리기' }).click()
  const response = await createResponse
  expect(response.status()).toBe(201)
  const data = (await response.json()) as { id: number }
  await expect(page).toHaveURL(new RegExp(`/community/posts/${data.id}`))
  return data.id
}

export async function deleteCommunityPostViaUi(page: Page, postId: number, title: string) {
  await openCommunityPostFromList(page, postId, title)
  page.once('dialog', (dialog) => void dialog.accept())
  const deleteResponse = page.waitForResponse(
    (response) =>
      response.url().includes('/api/community/posts/') &&
      response.request().method() === 'DELETE',
  )
  await page.getByRole('button', { name: '삭제', exact: true }).first().click()
  const response = await deleteResponse
  expect([200, 204]).toContain(response.status())
}

export async function expectMeUnauthorized(page: Page) {
  const status = await page.evaluate(async () => {
    const response = await fetch('/api/auth/me', { credentials: 'include' })
    return response.status
  })
  expect(status).toBe(401)
}

export async function expectMeAuthenticated(page: Page) {
  const status = await page.evaluate(async () => {
    const response = await fetch('/api/auth/me', { credentials: 'include' })
    return response.status
  })
  expect(status).toBe(200)
}

export async function expectCommunityReadable(page: Page) {
  const status = await page.evaluate(async () => {
    const response = await fetch('/api/community/posts?page=1&limit=5', {
      credentials: 'include',
    })
    return response.status
  })
  expect(status).toBe(200)
}

export async function confirmUnsavedLeaveIfOpen(
  page: Page,
  options: { appearTimeoutMs?: number } = {},
) {
  const appearTimeoutMs = options.appearTimeoutMs ?? 2_000
  const dialog = page.getByRole('dialog', { name: '작성 중' })
  try {
    await dialog.waitFor({ state: 'visible', timeout: appearTimeoutMs })
  } catch {
    return
  }
  await page.getByRole('button', { name: '나가기' }).click()
  await dialog.waitFor({ state: 'hidden', timeout: 5_000 })
}

export async function performLogout(page: Page) {
  const logoutResponse = page.waitForResponse(
    (response) =>
      response.url().includes('/api/auth/logout') && response.request().method() === 'POST',
  )
  await page.getByRole('button', { name: '로그아웃' }).click()

  const dialog = page.getByRole('dialog', { name: '작성 중' })
  const pollMs = 250
  const deadline = Date.now() + 30_000
  while (Date.now() < deadline) {
    const response = await Promise.race([
      logoutResponse,
      new Promise<null>((resolve) => {
        setTimeout(() => resolve(null), pollMs)
      }),
    ])
    if (response) {
      expect(response.status()).toBe(204)
      return
    }
    if (await dialog.isVisible()) {
      await page.getByRole('button', { name: '나가기' }).click()
      await dialog.waitFor({ state: 'hidden', timeout: 5_000 })
    }
  }

  const response = await logoutResponse
  expect(response.status()).toBe(204)
}

function headerAuth(page: Page) {
  return page.locator('.app-header__auth-inner')
}

export async function assertLogoutSuccessUi(page: Page) {
  await expect(page).toHaveURL(/\/(\?.*)?$/)
  const toast = page.locator('.app-toast')
  await expect(toast).toContainText('로그아웃되었습니다.')
  await expect(headerAuth(page).getByRole('button', { name: '로그인' })).toBeVisible()
  await expect(headerAuth(page).getByRole('button', { name: '로그아웃' })).toHaveCount(0)
  await expect(toast).toBeHidden({ timeout: 3_200 })
  await expectMeUnauthorized(page)
  await expectCommunityReadable(page)
}

export async function assertNoOwnerActions(page: Page) {
  await expect(page.getByRole('button', { name: '수정' })).toHaveCount(0)
  await expect(page.getByRole('button', { name: '삭제' })).toHaveCount(0)
}

export async function assertNoPersonalMypageContent(page: Page) {
  await expect(page.locator('.account-settings')).toHaveCount(0)
  await expect(page.locator('.mypage-profile-hero')).toHaveCount(0)
  await expect(page.getByRole('button', { name: '분석하고 저장' })).toHaveCount(0)
  await expect(page.getByRole('heading', { name: '내 커뮤니티 활동' })).toHaveCount(0)
}