import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { useParams, useSearchParams } from 'react-router-dom'
import GuardedLink from './GuardedLink.tsx'
import { useGuardedNavigate } from './useGuardedNavigate.ts'
import {
  fetchCommunityPostById,
  type CommunityPostResponse,
} from './api/community.ts'
import {
  parseCommunityCommentFocus,
  parseCommunityReturnPage,
  type CommunityFocusTarget,
} from './communityFocus.ts'
import CommunityPostListSection from './CommunityPostListSection.tsx'
import type { UserResponse } from './api/auth.ts'
import { useKoreaDayRefresh } from './useKoreaDayRefresh.ts'

type CommunityPostDetailPageProps = {
  authUser: UserResponse | null
  onProtectedAuthLost: () => void
}

export default function CommunityPostDetailPage({
  authUser,
  onProtectedAuthLost,
}: CommunityPostDetailPageProps) {
  const { postId: postIdParam } = useParams()
  const postId = Number(postIdParam)
  const [searchParams] = useSearchParams()
  const navigate = useGuardedNavigate()

  const returnPage = useMemo(() => parseCommunityReturnPage(searchParams), [searchParams])
  const listHref = `/community?page=${returnPage}`

  const focusTarget = useMemo((): CommunityFocusTarget | null => {
    if (!Number.isFinite(postId) || postId <= 0) {
      return null
    }
    const commentId = parseCommunityCommentFocus(searchParams)
    const target: CommunityFocusTarget = { postId }
    if (commentId !== undefined) {
      target.commentId = commentId
    }
    return target
  }, [postId, searchParams])

  const [post, setPost] = useState<CommunityPostResponse | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [koreaDayRefreshToken, setKoreaDayRefreshToken] = useState(0)
  const loadRevisionRef = useRef(0)
  const listOwnerRef = useRef<number | null>(null)

  const loadPost = useCallback(async () => {
    if (!Number.isFinite(postId) || postId <= 0) {
      setLoading(false)
      setError('글을 찾을 수 없습니다.')
      return
    }
    const revision = ++loadRevisionRef.current
    setLoading(true)
    setError(null)
    const result = await fetchCommunityPostById(postId)
    if (revision !== loadRevisionRef.current) {
      return
    }
    setLoading(false)
    if (!result.ok) {
      setPost(null)
      setError(result.status === 404 ? '글을 찾을 수 없습니다.' : '글을 불러올 수 없습니다.')
      return
    }
    setPost(result.data)
  }, [postId])

  useEffect(() => {
    void loadPost()
  }, [loadPost])

  useKoreaDayRefresh(() => {
    setKoreaDayRefreshToken((n) => n + 1)
    void loadPost()
  })

  useEffect(() => {
    listOwnerRef.current = authUser?.id ?? null
  }, [authUser?.id])

  return (
    <main className="app-main-inner page-community page-community--detail">
      <nav className="community-detail-nav" aria-label="글 상세">
        <GuardedLink to={listHref} className="community-back-link">
          목록으로
        </GuardedLink>
      </nav>

      <article className="community-board community-board--detail">
        {loading && <p className="status-muted community-board__status">글을 불러오는 중…</p>}
        {error && (
          <p className="alert alert--error" role="alert">
            {error}
          </p>
        )}
        {!loading && !error && post && (
          <CommunityPostListSection
            posts={[post]}
            authUser={authUser}
            listOwnerRef={listOwnerRef}
            focusTarget={focusTarget}
            presentation="detail"
            onPostUpdated={(updated) => {
              setPost(updated)
            }}
            onPostRemoved={() => {
              navigate(listHref, { replace: true })
            }}
            onProtectedAuthLost={() => {
              listOwnerRef.current = null
              onProtectedAuthLost()
            }}
            koreaDayRefreshToken={koreaDayRefreshToken}
          />
        )}
      </article>
    </main>
  )
}