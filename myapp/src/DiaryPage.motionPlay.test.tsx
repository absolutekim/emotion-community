import React from 'react'
import { cleanup, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import DiaryPage from './DiaryPage.tsx'
import type { UserResponse } from './api/auth.ts'
import { createDiary } from './api/diaries.ts'

const playTokenSeen: number[] = []

vi.mock('./api/diaries.ts', () => ({
  fetchDiaryPage: vi.fn(async () => ({ ok: true as const, data: { items: [], hasMore: false } })),
  createDiary: vi.fn(),
}))

vi.mock('./EmotionAnimatedResultCard.tsx', () => ({
  default: ({ playToken, emotionStored }: { playToken: number; emotionStored: string }) => {
    playTokenSeen.push(playToken)
    return (
      <div data-testid="motion-card" data-motion-play-token={playToken}>
        {emotionStored}
      </div>
    )
  },
}))

vi.mock('./MypageProfileHero.tsx', () => ({ default: () => null }))
vi.mock('./DiaryListSection.tsx', () => ({ default: () => null }))
vi.mock('./DiaryEmotionCalendar.tsx', () => ({ default: () => null }))
vi.mock('./CommunityReplyNotificationsSection.tsx', () => ({ default: () => null }))
vi.mock('./MyCommunityActivitySection.tsx', () => ({ default: () => null }))
vi.mock('./DiaryEmotionStats.tsx', () => ({ default: () => null }))

const authUser: UserResponse = {
  id: 1,
  loginId: 'motion_test',
  nickname: 'T',
  todayEmotionPublic: false,
}

describe('DiaryPage motion playToken (login save-only)', () => {
  beforeEach(() => {
    playTokenSeen.length = 0
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => {
        throw new Error('analyze must not be called when logged in')
      }),
    )
    vi.mocked(createDiary).mockResolvedValue({
      ok: true,
      data: {
        id: 99,
        content: 'draft',
        emotion: '기쁨',
        createdAt: new Date().toISOString(),
      },
    })
  })

  afterEach(() => {
    cleanup()
    vi.unstubAllGlobals()
    vi.clearAllMocks()
  })

  it('plays motion once from save response; keeps card after clearing input', async () => {
    const user = userEvent.setup()
    render(
      <DiaryPage
        authUser={authUser}
        onAuthUserChange={vi.fn()}
        onProtectedAuthLost={vi.fn()}
        onPasswordChangeSuccess={vi.fn()}
        onWithdrawSuccess={vi.fn()}
        registerClear={() => {}}
        registerStashDraft={() => {}}
      />,
    )

    expect(screen.queryByRole('button', { name: '대표 감정 확인' })).not.toBeInTheDocument()

    await user.type(screen.getByLabelText(/일기 내용/), '오늘 정말 행복해요')
    await user.click(screen.getByRole('button', { name: '분석하고 저장' }))

    await waitFor(() => {
      expect(screen.getByTestId('motion-card')).toHaveAttribute('data-motion-play-token', '1')
    })
    expect(vi.mocked(createDiary)).toHaveBeenCalledTimes(1)
    expect(screen.getByLabelText(/일기 내용/)).toHaveValue('')
    expect(Math.max(...playTokenSeen)).toBe(1)

    await user.type(screen.getByLabelText(/일기 내용/), '다음')
    expect(screen.queryByTestId('motion-card')).not.toBeInTheDocument()
  })

  it('keeps body on save failure', async () => {
    vi.mocked(createDiary).mockResolvedValue({
      ok: false,
      status: 500,
      message: '저장 실패',
    })
    const user = userEvent.setup()
    render(
      <DiaryPage
        authUser={authUser}
        onAuthUserChange={vi.fn()}
        onProtectedAuthLost={vi.fn()}
        onPasswordChangeSuccess={vi.fn()}
        onWithdrawSuccess={vi.fn()}
        registerClear={() => {}}
        registerStashDraft={() => {}}
      />,
    )

    const text = '오늘 정말 행복해요'
    await user.type(screen.getByLabelText(/일기 내용/), text)
    await user.click(screen.getByRole('button', { name: '분석하고 저장' }))

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('저장 실패')
    })
    expect(screen.getByLabelText(/일기 내용/)).toHaveValue(text)
    expect(screen.queryByTestId('motion-card')).not.toBeInTheDocument()
  })
})