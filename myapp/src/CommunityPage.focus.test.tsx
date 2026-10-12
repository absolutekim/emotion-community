import React from 'react'
import { cleanup, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import CommunityPage from './CommunityPage.tsx'
import type { CommunityPostResponse } from './api/community.ts'

const page11Posts: CommunityPostResponse[] = Array.from({ length: 20 }, (_, i) => ({
  id: 4000 + i,
  title: `p11-${i}`,
  body: 'b',
  authorUserId: 2,
  authorDisplayName: '회원',
  createdAt: '2026-12-01T00:00:00.000Z',
  recommendCount: 0,
  recommendedByMe: false,
  imageViewUrl: null,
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
      if (options?.focusPostId === 151) {
        return {
          ok: true as const,
          data: {
            items: [...page11Posts.slice(0, 9), post151, ...page11Posts.slice(9, 19)],
            hasMore: true,
            page: 11,
            pageSize: 20,
            totalCount: 250,
            totalPages: 13,
          },
        }
      }
      if (options?.page === 11) {
        return {
          ok: true as const,
          data: {
            items: [...page11Posts.slice(0, 9), post151, ...page11Posts.slice(9, 19)],
            hasMore: true,
            page: 11,
            pageSize: 20,
            totalCount: 250,
            totalPages: 13,
          },
        }
      }
      return {
        ok: true as const,
        data: {
          items: defaultTwenty,
          hasMore: true,
          page: 1,
          pageSize: 20,
          totalCount: 40,
          totalPages: 2,
        },
      }
    })
  })

  afterEach(() => {
    cleanup()
    vi.clearAllMocks()
  })

  it('loads focusPostId page once and keeps post 151 in the list', async () => {
    renderAt('/community?post=151&comment=76')

    await waitFor(() => {
      expect(screen.getByText('REPLY_THREAD_VERIFY')).toBeInTheDocument()
    })

    await waitFor(
      async () => {
        await new Promise((r) => setTimeout(r, 100))
        expect(mockedFetchPage).toHaveBeenCalledWith(
          expect.objectContaining({ focusPostId: 151, page: 1 }),
        )
        expect(screen.getByText('REPLY_THREAD_VERIFY')).toBeInTheDocument()
        expect(screen.getByTestId('focus-key')).toHaveTextContent('151:76')
      },
      { timeout: 3000 },
    )
  })

  it('loads page 1 when opening plain /community', async () => {
    renderAt('/community')

    await waitFor(() => {
      expect(mockedFetchPage).toHaveBeenCalledWith(expect.objectContaining({ page: 1 }))
      expect(screen.getByText('default-0')).toBeInTheDocument()
    })
  })
})