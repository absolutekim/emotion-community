import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import GuardedLink from './GuardedLink.tsx'
import { useGuardedNavigate } from './useGuardedNavigate.ts'
import { parseCommunityFocusSearchParams } from './communityFocus.ts'
import { COMMUNITY_PAGE_SIZE, parseCommunityPageParam } from './communityListPagination.ts'
import { communityComposePath } from './communityComposeRoutes.ts'
import { dispatchOpenLogin, setAuthReturnTo } from './authReturnNavigation.ts'
import { fetchCommunityPostsPage, type CommunityPostSummaryResponse } from './api/community.ts'
import CommunityListPagination from './CommunityListPagination.tsx'
import { formatCommunityListDate } from './communityListDisplay.ts'
import type { UserResponse } from './api/auth.ts'
import AuthorCommunityMeta from './AuthorCommunityMeta.tsx'
import { useKoreaDayRefresh } from './useKoreaDayRefresh.ts'
import ReadFetchErrorPanel from './ReadFetchErrorPanel.tsx'

type CommunityPageProps = {
  authUser: UserResponse | null
}

export default function CommunityPage({ authUser }: CommunityPageProps) {
  const [searchParams, setSearchParams] = useSearchParams()
  const navigate = useGuardedNavigate()
  const focusTarget = useMemo(
    () => parseCommunityFocusSearchParams(searchParams),
    [searchParams],
  )
  const pageFromUrl = useMemo(() => parseCommunityPageParam(searchParams), [searchParams])

  useEffect(() => {
    if (focusTarget === null) {
      return
    }
    const params = new URLSearchParams()
    if (focusTarget.commentId !== undefined) {
      params.set('comment', String(focusTarget.commentId))
    }
    const query = params.toString()
    navigate(`/community/posts/${focusTarget.postId}${query ? `?${query}` : ''}`, { replace: true })
  }, [focusTarget, navigate])

  const [posts, setPosts] = useState<CommunityPostSummaryResponse[]>([])
  const [listLoading, setListLoading] = useState(true)
  const [listPage, setListPage] = useState(1)
  const [listTotalPages, setListTotalPages] = useState(0)
  const [listError, setListError] = useState<string | null>(null)
  const [listRetrying, setListRetrying] = useState(false)

  const listRevisionRef = useRef(0)

  const loadListPage = useCallback(async () => {
    if (focusTarget !== null) {
      return
    }
    const revision = ++listRevisionRef.current
    setListLoading(true)
    setListError(null)

    const result = await fetchCommunityPostsPage({
      page: pageFromUrl,
      limit: COMMUNITY_PAGE_SIZE,
    })
    if (revision !== listRevisionRef.current) {
      return
    }
    setListLoading(false)
    setListRetrying(false)

    if (!result.ok) {
      setPosts([])
      setListError('공개 글 목록을 불러올 수 없습니다.')
      return
    }

    setPosts(result.data.items)
    setListPage(result.data.page)
    setListTotalPages(result.data.totalPages)
  }, [focusTarget, pageFromUrl])

  useEffect(() => {
    void loadListPage()
  }, [loadListPage])

  useKoreaDayRefresh(() => {
    void loadListPage()
  })

  const goToPage = useCallback(
    (target: number) => {
      if (target < 1 || (listTotalPages > 0 && target > listTotalPages)) {
        return
      }
      setSearchParams({ page: String(target) })
      window.scrollTo({ top: 0, behavior: 'smooth' })
    },
    [listTotalPages, setSearchParams],
  )

  function handleWriteClick() {
    const target = communityComposePath(listPage)
    if (authUser) {
      navigate(target)
      return
    }
    setAuthReturnTo(target)
    dispatchOpenLogin()
  }

  if (focusTarget !== null) {
    return (
      <main className="app-main-inner page-community">
        <p className="status-muted">글로 이동하는 중…</p>
      </main>
    )
  }

  return (
    <main className="app-main-inner page-community page-community--list">
      <header className="community-list-head">
        <h1 className="community-list-head__title">커뮤니티</h1>
        <button type="button" className="btn btn-primary btn--write" onClick={handleWriteClick}>
          글쓰기
        </button>
      </header>

      <section className="community-board" aria-busy={listLoading}>
        {listLoading && !listError && (
          <p className="status-muted community-board__status">목록을 불러오는 중…</p>
        )}
        {listError && (
          <ReadFetchErrorPanel
            message={listError}
            retrying={listRetrying || listLoading}
            onRetry={() => {
              setListRetrying(true)
              void loadListPage()
            }}
          />
        )}
        {!listLoading && !listError && posts.length === 0 && (
          <p className="empty-state">아직 공개 글이 없습니다.</p>
        )}
        {!listLoading && !listError && posts.length > 0 && (
          <>
            <div className="community-list__columns" aria-hidden>
              <span className="community-list__col community-list__col--title">제목</span>
              <span className="community-list__col community-list__col--author">글쓴이</span>
              <span className="community-list__col community-list__col--date">작성일</span>
            </div>
            <ul className="community-list">
              {posts.map((post) => (
                <li key={post.id} className="community-list__item">
                  <GuardedLink
                    to={`/community/posts/${post.id}?returnPage=${listPage}`}
                    className="community-list-row"
                  >
                    <span className="community-list-row__title">{post.title}</span>
                    <span className="community-list-row__sub">
                      <span className="community-list-row__author">
                        <AuthorCommunityMeta
                          displayName={post.authorDisplayName}
                          authorTodayEmotion={post.authorTodayEmotion}
                          avatarUrl={post.authorAvatarViewUrl}
                          size="sm"
                          emotionStyle="compact"
                        />
                      </span>
                      <span className="community-list-row__date">
                        {formatCommunityListDate(post.createdAt)}
                      </span>
                    </span>
                    {typeof post.commentCount === 'number' && post.commentCount > 0 && (
                      <span className="community-list-row__comments" aria-label={`댓글 ${post.commentCount}개`}>
                        {post.commentCount}
                      </span>
                    )}
                  </GuardedLink>
                </li>
              ))}
            </ul>
            <CommunityListPagination
              page={listPage}
              totalPages={listTotalPages}
              disabled={listLoading}
              onGoToPage={goToPage}
            />
          </>
        )}
      </section>
    </main>
  )
}