import React from 'react'
import { cleanup, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import DiaryPage from './DiaryPage.tsx'
import type { UserResponse } from './api/auth.ts'

vi.mock('./api/diaries.ts', () => ({
  fetchDiaryPage: vi.fn(async () => ({ ok: true as const, data: { items: [], hasMore: false } })),
  createDiary: vi.fn(),
}))

vi.mock('./MypageProfileHero.tsx', () => ({ default: () => null }))
vi.mock('./DiaryListSection.tsx', () => ({ default: () => null }))
vi.mock('./DiaryEmotionCalendar.tsx', () => ({ default: () => null }))
vi.mock('./CommunityReplyNotificationsSection.tsx', () => ({ default: () => null }))
vi.mock('./MyCommunityActivitySection.tsx', () => ({ default: () => null }))

const userA: UserResponse = { id: 101, loginId: 'diary_a', nickname: 'A', todayEmotionPublic: false }
const userB: UserResponse = { id: 202, loginId: 'diary_b', nickname: 'B', todayEmotionPublic: false }

function renderDiary(authUser: UserResponse | null) {
  const registerClear = vi.fn()
  const onAuthUserChange = vi.fn()
  const view = render(
    <DiaryPage
      authUser={authUser}
      onAuthUserChange={onAuthUserChange}
      onProtectedAuthLost={vi.fn()}
      onPasswordChangeSuccess={vi.fn()}
      onWithdrawSuccess={vi.fn()}
      registerClear={(fn) => {
        registerClear(fn)
      }}
      registerStashDraft={() => {}}
    />,
  )
  return { ...view, registerClear, onAuthUserChange }
}

describe('DiaryPage auth boundary (rendered)', () => {
  beforeEach(() => {
    vi.stubGlobal(
      'fetch',
      vi.fn(() => new Promise(() => {})),
    )
  })

  afterEach(() => {
    cleanup()
    vi.unstubAllGlobals()
  })

  it('does not apply A analyze result after switching to B', async () => {
    const user = userEvent.setup()
    let resolveAnalyze: (value: Response) => void
    const analyzePromise = new Promise<Response>((resolve) => {
      resolveAnalyze = resolve
    })
    vi.stubGlobal('fetch', vi.fn(() => analyzePromise))

    const { rerender } = renderDiary(null)
    const textarea = screen.getByLabelText(/일기 내용/)
    await user.type(textarea, 'A only draft')
    await user.click(screen.getByRole('button', { name: '대표 감정 확인' }))

    rerender(
      <DiaryPage
        authUser={userB}
        onAuthUserChange={vi.fn()}
        onProtectedAuthLost={vi.fn()}
      onPasswordChangeSuccess={vi.fn()}
      onWithdrawSuccess={vi.fn()}
        registerClear={() => {}}
        registerStashDraft={() => {}}
      />,
    )

    expect(screen.queryByText('행복')).not.toBeInTheDocument()

    resolveAnalyze!(
      new Response(JSON.stringify({ emotion: '행복' }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }),
    )

    await waitFor(() => {
      expect(screen.queryByText('행복')).not.toBeInTheDocument()
    })
  })

  it('keeps draft when the same user identity is refreshed', async () => {
    const user = userEvent.setup()
    const { rerender } = renderDiary(userA)
    const textarea = screen.getByLabelText(/일기 내용/)
    await user.type(textarea, 'still mine')

    rerender(
      <DiaryPage
        authUser={{ ...userA, nickname: 'A refreshed' }}
        onAuthUserChange={vi.fn()}
        onProtectedAuthLost={vi.fn()}
      onPasswordChangeSuccess={vi.fn()}
      onWithdrawSuccess={vi.fn()}
        registerClear={() => {}}
        registerStashDraft={() => {}}
      />,
    )

    expect(screen.getByLabelText(/일기 내용/)).toHaveValue('still mine')
  })
})