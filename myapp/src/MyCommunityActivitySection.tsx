import { useCallback, useEffect, useState, type MutableRefObject } from 'react'
import GuardedLink from './GuardedLink.tsx'
import {
  fetchMyCommunityComments,
  fetchMyCommunityPosts,
  type MyCommunityCommentItem,
  type MyCommunityPostItem,
} from './api/community.ts'
import { handleProtectedApiFailure } from './authProtectedApi.ts'
import { communityFocusPath } from './communityFocus.ts'

type MyCommunityActivitySectionProps = {
  userId: number
  listOwnerRef: MutableRefObject<number | null>
  onProtectedAuthLost: () => void
}

function formatCreatedAt(iso: string): string {
  const date = new Date(iso)
  if (Number.isNaN(date.getTime())) {
    return iso
  }
  return date.toLocaleString('ko-KR')
}

export default function MyCommunityActivitySection({
  userId,
  listOwnerRef,
  onProtectedAuthLost,
}: MyCommunityActivitySectionProps) {
  const [posts, setPosts] = useState<MyCommunityPostItem[]>([])
  const [comments, setComments] = useState<MyCommunityCommentItem[]>([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const load = useCallback(async (ownerId: number) => {
    listOwnerRef.current = ownerId
    setLoading(true)
    setError(null)

    const [postsResult, commentsResult] = await Promise.all([
      fetchMyCommunityPosts(),
      fetchMyCommunityComments(),
    ])
    setLoading(false)

    if (listOwnerRef.current !== ownerId) {
      return
    }
    if (!postsResult.ok) {
      if (await handleProtectedApiFailure(postsResult.status, null)) {
        onProtectedAuthLost()
        return
      }
    }
    if (!commentsResult.ok) {
      if (await handleProtectedApiFailure(commentsResult.status, null)) {
        onProtectedAuthLost()
        return
      }
    }
    if (!postsResult.ok || !commentsResult.ok) {
      setPosts([])
      setComments([])
      setError('커뮤니티 활동 목록을 불러오지 못했습니다.')
      return
    }
    setPosts(postsResult.data)
    setComments(commentsResult.data)
  }, [listOwnerRef, onProtectedAuthLost])

  useEffect(() => {
    void load(userId)
  }, [userId, load])

  return (
    <section className="card my-community" aria-labelledby="my-community-title">
      <h2 id="my-community-title" className="section-title">
        내 커뮤니티 활동
      </h2>
      {error && (
        <p className="alert alert--error" role="alert">
          {error}
        </p>
      )}
      {loading && posts.length === 0 && comments.length === 0 && (
        <p className="status-muted">불러오는 중…</p>
      )}

      <div className="my-community__block">
        <h3 className="my-community__subtitle">내가 쓴 글</h3>
        {posts.length === 0 && !loading ? (
          <p className="status-muted">작성한 공개 글이 없습니다.</p>
        ) : (
          <ul className="my-community__list">
            {posts.map((post) => (
              <li key={post.id} className="my-community__item">
                <GuardedLink className="my-community__link" to={communityFocusPath(post.id)}>
                  <span className="my-community__primary">{post.title}</span>
                  <span className="my-community__meta">{formatCreatedAt(post.createdAt)}</span>
                </GuardedLink>
              </li>
            ))}
          </ul>
        )}
      </div>

      <div className="my-community__block">
        <h3 className="my-community__subtitle">내가 쓴 댓글</h3>
        {comments.length === 0 && !loading ? (
          <p className="status-muted">작성한 댓글이 없습니다.</p>
        ) : (
          <ul className="my-community__list">
            {comments.map((comment) => (
              <li key={comment.id} className="my-community__item">
                <GuardedLink
                  className="my-community__link"
                  to={communityFocusPath(comment.postId, comment.id)}
                >
                  <span className="my-community__post-ref">글: {comment.postTitle}</span>
                  <span className="my-community__primary my-community__preview">
                    {comment.bodyPreview}
                  </span>
                  <span className="my-community__meta">{formatCreatedAt(comment.createdAt)}</span>
                </GuardedLink>
              </li>
            ))}
          </ul>
        )}
      </div>
    </section>
  )
}