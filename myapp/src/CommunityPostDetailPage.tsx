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
import CommunityPostNotFoundPanel from './CommunityPostNotFoundPanel.tsx'
import ReadFetchErrorPanel from './ReadFetchErrorPanel.tsx'
import type { UserResponse } from './api/auth.ts'
import { useKoreaDayRefresh } from './useKoreaDayRefresh.ts'
import { COMMUNITY_POST_DELETED_TOAST_MESSAGE } from './appToastMessages.ts'

type CommunityPostDetailPageProps = {
  authUser: UserResponse | null
  onProtectedAuthLost: () => void
  onShowToast?: (message: string) => void
}

type PostViewState = 'loading' | 'ready' | 'not-found' | 'error'

export default function CommunityPostDetailPage({
  authUser,
  onProtectedAuthLost,
  onShowToast,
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
  const [viewState, setViewState] = useState<PostViewState>('loading')
  const [koreaDayRefreshToken, setKoreaDayRefreshToken] = useState(0)
  const loadRevisionRef = useRef(0)
  const listOwnerRef = useRef<number | null>(null)
  const [postFetchRetrying, setPostFetchRetrying] = useState(false)

  const loadPost = useCallback(async () => {
    if (!Number.isFinite(postId) || postId <= 0) {
      setViewState('not-found')
      setPost(null)
      return
    }
    const revision = ++loadRevisionRef.current
    setViewState('loading')
    const result = await fetchCommunityPostById(postId)
    if (revision !== loadRevisionRef.current) {
      return
    }
    if (!result.ok) {
      setPost(null)
      setViewState(result.status === 404 ? 'not-found' : 'error')
      setPostFetchRetrying(false)
      return
    }
    setPost(result.data)
    setViewState('ready')
    setPostFetchRetrying(false)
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
        {viewState === 'loading' && (
          <p className="status-muted community-board__status">글을 불러오는 중…</p>
        )}
        {viewState === 'not-found' && <CommunityPostNotFoundPanel listHref={listHref} />}
        {viewState === 'error' && (
          <ReadFetchErrorPanel
            message="게시글을 불러올 수 없습니다. 네트워크 또는 서버 상태를 확인해 주세요."
            retrying={postFetchRetrying}
            onRetry={() => {
              setPostFetchRetrying(true)
              void loadPost()
            }}
          />
        )}
        {viewState === 'ready' && post && (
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
              onShowToast?.(COMMUNITY_POST_DELETED_TOAST_MESSAGE)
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