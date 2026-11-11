import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { parseCommunityFocusSearchParams } from './communityFocus.ts'
import { COMMUNITY_PAGE_SIZE, parseCommunityPageParam } from './communityListPagination.ts'
import { communityComposePath } from './communityComposeRoutes.ts'
import { dispatchOpenLogin, setAuthReturnTo } from './authReturnNavigation.ts'
import { fetchCommunityPostsPage, type CommunityPostSummaryResponse } from './api/community.ts'
import CommunityListPagination from './CommunityListPagination.tsx'
import type { UserResponse } from './api/auth.ts'

type CommunityPageProps = {
  authUser: UserResponse | null
}

export default function CommunityPage({ authUser }: CommunityPageProps) {
  const [searchParams, setSearchParams] = useSearchParams()
  const navigate = useNavigate()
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

  const listRevisionRef = useRef(0)

  const loadListPage = useCallback(async () => {
    if (focusTarget !== null) {
      return
    }
    const revision = listRevisionRef.current
    setListLoading(true)
    setListError(null)
    setPosts([])

    const result = await fetchCommunityPostsPage({
      page: pageFromUrl,
      limit: COMMUNITY_PAGE_SIZE,
    })
    if (revision !== listRevisionRef.current) {
      return
    }
    setListLoading(false)

    if (!result.ok) {
      setListError('공개 글 목록을 불러올 수 없습니다.')
      return
    }

    setPosts(result.data.items)
    setListPage(result.data.page)
    setListTotalPages(result.data.totalPages)
  }, [focusTarget, pageFromUrl])

  useEffect(() => {
    listRevisionRef.current += 1
    void loadListPage()
  }, [loadListPage])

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
    <main className="app-main-inner page-community">
      <h1 className="page-title">커뮤니티</h1>

      <section className="card community-feed">
        <div className="community-feed__header">
          <h2 className="section-title community-feed__title">공개 글</h2>
          <button type="button" className="btn btn-primary btn--compact" onClick={handleWriteClick}>
            글쓰기
          </button>
        </div>
        {listLoading && <p className="status-muted">목록을 불러오는 중…</p>}
        {listError && (
          <p className="alert alert--error" role="alert">
            {listError}
          </p>
        )}
        {!listLoading && !listError && posts.length === 0 && (
          <p className="empty-state">아직 공개 글이 없습니다.</p>
        )}
        {!listLoading && !listError && posts.length > 0 && (
          <>
            <ul className="community-title-list">
              {posts.map((post) => (
                <li key={post.id} className="community-title-list__item">
                  <Link
                    to={`/community/posts/${post.id}?returnPage=${listPage}`}
                    className="community-title-list__link"
                  >
                    {post.title}
                  </Link>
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