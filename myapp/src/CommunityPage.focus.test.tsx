import React from 'react'
import { cleanup, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import CommunityPage from './CommunityPage.tsx'
import type { CommunityPostResponse } from './api/community.ts'

const post151: CommunityPostResponse = {
  id: 151,
  title: 'REPLY_THREAD_VERIFY',
  body: 'body',
  authorUserId: 1,
  authorDisplayName: '회원',
  createdAt: '2026-11-28T07:55:07.000Z',
  recommendCount: 0,
  recommendedByMe: false,
  imageViewUrl: null,
}

const newerThan151: CommunityPostResponse[] = Array.from({ length: 3 }, (_, i) => ({
  id: 200 + i,
  title: `newer-${i}`,
  body: 'b',
  authorUserId: 2,
  authorDisplayName: '회원',
  createdAt: '2026-12-01T00:00:00.000Z',
  recommendCount: 0,
  recommendedByMe: false,
  imageViewUrl: null,
}))

const defaultTwenty: CommunityPostResponse[] = Array.from({ length: 20 }, (_, i) => ({
  id: 9000 + i,
  title: `default-${i}`,
  body: 'b',
  authorUserId: 2,
  authorDisplayName: '회원',
  createdAt: '2026-12-01T00:00:00.000Z',
  recommendCount: 0,
  recommendedByMe: false,
  imageViewUrl: null,
}))

vi.mock('./api/community.ts', async (importOriginal) => {
  const actual = await importOriginal<typeof import('./api/community.ts')>()
  return {
    ...actual,
    fetchCommunityPostsPage: vi.fn(),
    requestCommunityPostImageUpload: vi.fn(),
    abandonCommunityPostImageUpload: vi.fn(),
    createCommunityPost: vi.fn(),
  }
})

import { fetchCommunityPostsPage } from './api/community.ts'

const mockedFetchPage = vi.mocked(fetchCommunityPostsPage)

vi.mock('./CommunityPostListSection.tsx', () => ({
  default: ({
    posts,
    focusTarget,
  }: {
    posts: CommunityPostResponse[]
    focusTarget: { postId: number; commentId?: number } | null
  }) => (
    <div>
      <span data-testid="focus-key">
        {focusTarget ? `${focusTarget.postId}:${focusTarget.commentId ?? ''}` : 'none'}
      </span>
      <ul>
        {posts.map((p) => (
          <li key={p.id}>{p.title}</li>
        ))}
      </ul>
    </div>
  ),
}))

function renderAt(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/community" element={<CommunityPage authUser={null} />} />
      </Routes>
    </MemoryRouter>,
  )
}

describe('CommunityPage focus deep link', () => {
  beforeEach(() => {
    mockedFetchPage.mockReset()
    mockedFetchPage.mockImplementation(async (options) => {
      if (options?.aroundPostId === 151) {
        return {
          ok: true as const,
          data: {
            items: [...newerThan151, post151],
            hasMore: true,
            hasMoreNewer: true,
          },
        }
      }
      return { ok: true as const, data: { items: defaultTwenty, hasMore: true } }
    })
  })

  afterEach(() => {
    cleanup()
    vi.clearAllMocks()
  })

  it('loads aroundPostId once and keeps post 151 after focus settle (no default refetch)', async () => {
    renderAt('/community?post=151&comment=76')

    await waitFor(() => {
      expect(screen.getByText('REPLY_THREAD_VERIFY')).toBeInTheDocument()
      expect(screen.getByText('newer-0')).toBeInTheDocument()
    })

    await waitFor(
      async () => {
        await new Promise((r) => setTimeout(r, 100))
        expect(mockedFetchPage).toHaveBeenCalledTimes(1)
        expect(mockedFetchPage).toHaveBeenCalledWith({ aroundPostId: 151 })
        expect(screen.getByText('REPLY_THREAD_VERIFY')).toBeInTheDocument()
        expect(screen.getByTestId('focus-key')).toHaveTextContent('151:76')
      },
      { timeout: 3000 },
    )
  })

  it('loads default 20 when opening plain /community', async () => {
    renderAt('/community')

    await waitFor(() => {
      expect(mockedFetchPage).toHaveBeenCalledWith(undefined)
      expect(screen.getByText('default-0')).toBeInTheDocument()
    })
  })
})