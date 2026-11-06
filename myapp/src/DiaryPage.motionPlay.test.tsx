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

vi.mock('./NicknameSettingsCard.tsx', () => ({ default: () => null }))
vi.mock('./DiaryListSection.tsx', () => ({ default: () => null }))
vi.mock('./DiaryEmotionCalendar.tsx', () => ({ default: () => null }))
vi.mock('./CommunityReplyNotificationsSection.tsx', () => ({ default: () => null }))
vi.mock('./MyCommunityActivitySection.tsx', () => ({ default: () => null }))
vi.mock('./DiaryEmotionStats.tsx', () => ({ default: () => null }))

const authUser: UserResponse = { id: 1, loginId: 'motion_test', nickname: 'T' }

describe('DiaryPage motion playToken', () => {
  beforeEach(() => {
    playTokenSeen.length = 0
    vi.stubGlobal(
      'fetch',
      vi.fn(async () =>
        new Response(JSON.stringify({ emotion: '기쁨' }), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        }),
      ),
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

  it('increments playToken once on analyze success, not again on save', async () => {
    const user = userEvent.setup()
    render(
      <DiaryPage authUser={authUser} onAuthUserChange={vi.fn()} registerClear={() => {}} />,
    )

    await user.type(screen.getByLabelText(/일기 내용/), '오늘 정말 행복해요')
    await user.click(screen.getByRole('button', { name: '대표 감정 확인' }))

    await waitFor(() => {
      expect(screen.getByTestId('motion-card')).toHaveAttribute('data-motion-play-token', '1')
    })
    expect(Math.max(...playTokenSeen)).toBe(1)

    await user.click(screen.getByRole('button', { name: '분석하고 저장' }))

    await waitFor(() => {
      expect(screen.queryByTestId('motion-card')).not.toBeInTheDocument()
    })
    expect(Math.max(...playTokenSeen)).toBe(1)
    expect(playTokenSeen.filter((n) => n === 2)).toHaveLength(0)
  })
})