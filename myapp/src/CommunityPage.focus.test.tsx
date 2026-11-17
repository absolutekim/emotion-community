import React from 'react'
import { cleanup, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import CommunityPage from './CommunityPage.tsx'
import CommunityPostDetailPage from './CommunityPostDetailPage.tsx'
import type { CommunityPostSummaryResponse } from './api/community.ts'
import type { CommunityPostResponse } from './api/community.ts'

const defaultTwenty: CommunityPostSummaryResponse[] = Array.from({ length: 20 }, (_, i) => ({
  id: 9000 + i,
  title: `default-${i}`,
  authorDisplayName: '회원',
  createdAt: '2026-12-01T12:00:00.000Z',
}))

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

vi.mock('./api/community.ts', async (importOriginal) => {
  const actual = await importOriginal<typeof import('./api/community.ts')>()
  return {
    ...actual,
    fetchCommunityPostsPage: vi.fn(),
    fetchCommunityPostById: vi.fn(),
    requestCommunityPostImageUpload: vi.fn(),
    abandonCommunityPostImageUpload: vi.fn(),
    createCommunityPost: vi.fn(),
  }
})

import { fetchCommunityPostsPage, fetchCommunityPostById } from './api/community.ts'

const mockedFetchPage = vi.mocked(fetchCommunityPostsPage)
const mockedFetchById = vi.mocked(fetchCommunityPostById)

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

function renderRoutes(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/community" element={<CommunityPage authUser={null} />} />
        <Route path="/community/posts/:postId" element={<CommunityPostDetailPage authUser={null} />} />
      </Routes>
    </MemoryRouter>,
  )
}

describe('Community legacy focus deep link', () => {
  beforeEach(() => {
    mockedFetchPage.mockReset()
    mockedFetchById.mockReset()
    mockedFetchPage.mockResolvedValue({
      ok: true as const,
      data: {
        items: defaultTwenty,
        hasMore: true,
        page: 1,
        pageSize: 20,
        totalCount: 40,
        totalPages: 2,
      },
    })
    mockedFetchById.mockResolvedValue({
      ok: true as const,
      data: post151,
    })
  })

  afterEach(() => {
    cleanup()
    vi.clearAllMocks()
  })

  it('redirects ?post=&comment= to post detail with comment focus', async () => {
    renderRoutes('/community?post=151&comment=76')

    await waitFor(() => {
      expect(mockedFetchById).toHaveBeenCalledWith(151)
      expect(screen.getByText('REPLY_THREAD_VERIFY')).toBeInTheDocument()
      expect(screen.getByTestId('focus-key')).toHaveTextContent('151:76')
    })
    expect(mockedFetchPage).not.toHaveBeenCalled()
  })

  it('loads page 1 when opening plain /community', async () => {
    renderRoutes('/community')

    await waitFor(() => {
      expect(mockedFetchPage).toHaveBeenCalledWith(expect.objectContaining({ page: 1 }))
      expect(screen.getByText('default-0')).toBeInTheDocument()
    })
  })
})