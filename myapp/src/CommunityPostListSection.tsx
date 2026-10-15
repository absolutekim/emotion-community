import { useEffect, useRef, useState, type ChangeEvent, type CSSProperties, type MutableRefObject, type ReactNode } from 'react'
import type { CommunityFocusTarget } from './communityFocus.ts'
import {
  cancelCommunityPostRecommend,
  createCommunityPostComment,
  deleteCommunityPost,
  deleteCommunityPostComment,
  fetchCommunityPostComments,
  recommendCommunityPost,
  updateCommunityPost,
  updateCommunityPostComment,
  type CommunityPostCommentResponse,
  type CommunityPostResponse,
} from './api/community.ts'
import type { UserResponse } from './api/auth.ts'
import { buildCommentTree, type CommentTreeNode } from './communityCommentTree.ts'

type CommunityPostListSectionProps = {
  posts: CommunityPostResponse[]
  listHasMore: boolean
  listHasMoreNewer?: boolean
  listLoadMoreLoading: boolean
  listLoadNewerLoading?: boolean
  onLoadMore: () => void
  onLoadNewer?: () => void
  authUser: UserResponse | null
  listOwnerRef: MutableRefObject<number | null>
  onPostUpdated: (post: CommunityPostResponse) => void
  onPostRemoved: (id: number) => void
  onAuthCleared: () => void
  focusTarget?: CommunityFocusTarget | null
}

function formatCreatedAt(iso: string): string {
  const date = new Date(iso)
  if (Number.isNaN(date.getTime())) {
    return iso
  }
  return date.toLocaleString('ko-KR')
}

export default function CommunityPostListSection({
  posts,
  listHasMore,
  listHasMoreNewer = false,
  listLoadMoreLoading,
  listLoadNewerLoading = false,
  onLoadMore,
  onLoadNewer,
  authUser,
  listOwnerRef,
  onPostUpdated,
  onPostRemoved,
  onAuthCleared,
  focusTarget = null,
}: CommunityPostListSectionProps) {
  const appliedFocusRef = useRef<string | null>(null)
  const loadNewerSentinelRef = useRef<HTMLDivElement | null>(null)
  const [focusScrollSettled, setFocusScrollSettled] = useState(focusTarget == null)

  useEffect(() => {
    setFocusScrollSettled(focusTarget == null)
  }, [focusTarget])

  useEffect(() => {
    if (!focusScrollSettled || !listHasMoreNewer || !onLoadNewer || listLoadNewerLoading) {
      return
    }
    const sentinel = loadNewerSentinelRef.current
    if (!sentinel) {
      return
    }
    const observer = new IntersectionObserver(
      (entries) => {
        if (entries.some((entry) => entry.isIntersecting)) {
          onLoadNewer()
        }
      },
      { root: null, rootMargin: '120px 0px 0px 0px', threshold: 0 },
    )
    observer.observe(sentinel)
    return () => observer.disconnect()
  }, [focusScrollSettled, listHasMoreNewer, listLoadNewerLoading, onLoadNewer, posts.length])
  const [editingId, setEditingId] = useState<number | null>(null)
  const [editTitle, setEditTitle] = useState('')
  const [editBody, setEditBody] = useState('')
  const [editError, setEditError] = useState<string | null>(null)
  const [editSaving, setEditSaving] = useState(false)
  const [deletingId, setDeletingId] = useState<number | null>(null)
  const [expandedCommentsPostId, setExpandedCommentsPostId] = useState<number | null>(null)
  const [commentsByPostId, setCommentsByPostId] = useState<Record<number, CommunityPostCommentResponse[]>>({})
  const [commentsLoadingPostId, setCommentsLoadingPostId] = useState<number | null>(null)
  const [commentsError, setCommentsError] = useState<string | null>(null)
  const [commentDraftByPostId, setCommentDraftByPostId] = useState<Record<number, string>>({})
  const [commentSubmittingPostId, setCommentSubmittingPostId] = useState<number | null>(null)
  const [deletingCommentId, setDeletingCommentId] = useState<number | null>(null)
  const [editingCommentId, setEditingCommentId] = useState<number | null>(null)
  const [editCommentBody, setEditCommentBody] = useState('')
  const [commentEditSaving, setCommentEditSaving] = useState(false)
  const [replyingTo, setReplyingTo] = useState<{
    postId: number
    parentId: number
    displayName: string
  } | null>(null)
  const [replyDraft, setReplyDraft] = useState('')
  const [replySubmittingParentId, setReplySubmittingParentId] = useState<number | null>(null)
  const [recommendingPostId, setRecommendingPostId] = useState<number | null>(null)

  function cancelEdit() {
    setEditingId(null)
    setEditTitle('')
    setEditBody('')
    setEditError(null)
    setEditSaving(false)
  }

  useEffect(() => {
    cancelEdit()
    setDeletingId(null)
    setExpandedCommentsPostId(null)
    setCommentsByPostId({})
    setCommentsLoadingPostId(null)
    setCommentsError(null)
    setCommentDraftByPostId({})
    setCommentSubmittingPostId(null)
    setDeletingCommentId(null)
    setEditingCommentId(null)
    setEditCommentBody('')
    setCommentEditSaving(false)
    setReplyingTo(null)
    setReplyDraft('')
    setReplySubmittingParentId(null)
    setRecommendingPostId(null)
  }, [authUser?.id])

  useEffect(() => {
    if (focusTarget === null) {
      appliedFocusRef.current = null
      setFocusScrollSettled(true)
      return
    }
    if (!posts.some((post) => post.id === focusTarget.postId)) {
      return
    }
    const focusKey = `${focusTarget.postId}:${focusTarget.commentId ?? ''}`
    if (appliedFocusRef.current === focusKey) {
      return
    }
    void (async () => {
      await new Promise<void>((resolve) => {
        requestAnimationFrame(() => resolve())
      })
      document
        .getElementById(`community-post-${focusTarget.postId}`)
        ?.scrollIntoView({ behavior: 'smooth', block: 'start' })

      if (focusTarget.commentId === undefined) {
        appliedFocusRef.current = focusKey
        setFocusScrollSettled(true)
        return
      }

      setExpandedCommentsPostId(focusTarget.postId)
      let comments: CommunityPostCommentResponse[] | undefined = commentsByPostId[focusTarget.postId]
      if (!comments) {
        comments = (await loadComments(focusTarget.postId)) ?? undefined
      }
      if (!comments) {
        setFocusScrollSettled(true)
        return
      }

      let commentEl: HTMLElement | null = null
      for (let attempt = 0; attempt < 40; attempt += 1) {
        await new Promise<void>((resolve) => {
          requestAnimationFrame(() => resolve())
        })
        commentEl = document.getElementById(`community-comment-${focusTarget.commentId}`)
        if (commentEl) {
          break
        }
        await new Promise<void>((resolve) => {
          setTimeout(resolve, 50)
        })
      }
      if (!commentEl) {
        setFocusScrollSettled(true)
        return
      }
      commentEl.scrollIntoView({ behavior: 'smooth', block: 'center' })
      commentEl.classList.add('post-comments__item--focus')
      window.setTimeout(() => {
        commentEl?.classList.remove('post-comments__item--focus')
      }, 4000)
      appliedFocusRef.current = focusKey
      setFocusScrollSettled(true)
    })()
  // loadComments is stable enough for focus handling; commentsByPostId triggers re-run after load.
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [focusTarget, posts, commentsByPostId])

  async function loadComments(postId: number): Promise<CommunityPostCommentResponse[] | null> {
    setCommentsLoadingPostId(postId)
    setCommentsError(null)
    try {
      const list = await fetchCommunityPostComments(postId)
      setCommentsByPostId((prev) => ({ ...prev, [postId]: list }))
      return list
    } catch {
      setCommentsError('댓글을 불러오지 못했습니다.')
      return null
    } finally {
      setCommentsLoadingPostId(null)
    }
  }

  async function toggleComments(postId: number) {
    if (expandedCommentsPostId === postId) {
      setExpandedCommentsPostId(null)
      setCommentsError(null)
      return
    }
    setExpandedCommentsPostId(postId)
    if (!(postId in commentsByPostId)) {
      await loadComments(postId)
    }
  }

  async function handleCommentSubmit(postId: number) {
    if (commentSubmittingPostId !== null) return
    const draft = (commentDraftByPostId[postId] ?? '').trim()
    if (!draft) return

    const ownerAtStart = listOwnerRef.current
    if (ownerAtStart === null) {
      onAuthCleared()
      return
    }

    setCommentSubmittingPostId(postId)
    setCommentsError(null)

    const result = await createCommunityPostComment(postId, draft)
    setCommentSubmittingPostId(null)

    if (listOwnerRef.current !== ownerAtStart) {
      return
    }

    if (!result.ok) {
      setCommentsError(result.message ?? '댓글 작성에 실패했습니다.')
      return
    }

    setCommentDraftByPostId((prev) => ({ ...prev, [postId]: '' }))
    setCommentsByPostId((prev) => {
      const existing = prev[postId] ?? []
      return { ...prev, [postId]: [...existing, result.data] }
    })
  }

  function startCommentEdit(comment: CommunityPostCommentResponse) {
    if (comment.deleted) return
    cancelReply()
    setEditingCommentId(comment.id)
    setEditCommentBody(comment.body)
    setCommentsError(null)
  }

  function cancelCommentEdit() {
    setEditingCommentId(null)
    setEditCommentBody('')
    setCommentEditSaving(false)
    setCommentsError(null)
  }

  async function handleCommentSave(commentId: number, postId: number) {
    if (commentEditSaving) return
    const trimmed = editCommentBody.trim()
    if (!trimmed) {
      setCommentsError('댓글 내용을 입력해 주세요.')
      return
    }

    const ownerAtStart = listOwnerRef.current
    if (ownerAtStart === null) {
      onAuthCleared()
      return
    }

    setCommentEditSaving(true)
    setCommentsError(null)

    const result = await updateCommunityPostComment(commentId, trimmed)
    setCommentEditSaving(false)

    if (listOwnerRef.current !== ownerAtStart) {
      return
    }

    if (!result.ok) {
      setCommentsError(result.message ?? '댓글 수정에 실패했습니다.')
      return
    }

    setCommentsByPostId((prev) => ({
      ...prev,
      [postId]: (prev[postId] ?? []).map((c) => (c.id === commentId ? result.data : c)),
    }))
    cancelCommentEdit()
  }

  async function handleCommentDelete(commentId: number, postId: number) {
    if (deletingCommentId !== null) return
    if (!window.confirm('이 댓글을 삭제할까요?')) {
      return
    }

    const ownerAtStart = listOwnerRef.current
    if (ownerAtStart === null) {
      onAuthCleared()
      return
    }

    setDeletingCommentId(commentId)
    setCommentsError(null)

    const result = await deleteCommunityPostComment(commentId)
    setDeletingCommentId(null)

    if (listOwnerRef.current !== ownerAtStart) {
      return
    }

    if (!result.ok) {
      setCommentsError(result.message ?? '댓글 삭제에 실패했습니다.')
      return
    }

    await loadComments(postId)
    if (replyingTo?.parentId === commentId) {
      setReplyingTo(null)
      setReplyDraft('')
    }
  }

  function startReply(postId: number, parent: CommunityPostCommentResponse) {
    setReplyingTo({
      postId,
      parentId: parent.id,
      displayName: parent.authorDisplayName || '회원',
    })
    setReplyDraft('')
    setCommentsError(null)
    cancelCommentEdit()
  }

  function cancelReply() {
    setReplyingTo(null)
    setReplyDraft('')
    setReplySubmittingParentId(null)
  }

  async function handleReplySubmit(postId: number, parentId: number) {
    if (replySubmittingParentId !== null) return
    const draft = replyDraft.trim()
    if (!draft) return

    const ownerAtStart = listOwnerRef.current
    if (ownerAtStart === null) {
      onAuthCleared()
      return
    }

    setReplySubmittingParentId(parentId)
    setCommentsError(null)

    const result = await createCommunityPostComment(postId, draft, parentId)
    setReplySubmittingParentId(null)

    if (listOwnerRef.current !== ownerAtStart) {
      return
    }

    if (!result.ok) {
      setCommentsError(result.message ?? '답글 작성에 실패했습니다.')
      return
    }

    setCommentsByPostId((prev) => {
      const existing = prev[postId] ?? []
      return { ...prev, [postId]: [...existing, result.data] }
    })
    cancelReply()
  }

  function startEdit(post: CommunityPostResponse) {
    setEditingId(post.id)
    setEditTitle(post.title)
    setEditBody(post.body)
    setEditError(null)
  }

  async function handleEditSave(postId: number) {
    if (editSaving) return
    const trimmedTitle = editTitle.trim()
    const trimmedBody = editBody.trim()
    if (!trimmedTitle || !trimmedBody) {
      setEditError('제목과 본문을 입력해 주세요.')
      return
    }

    const ownerAtStart = listOwnerRef.current
    if (ownerAtStart === null) {
      onAuthCleared()
      return
    }

    setEditSaving(true)
    setEditError(null)

    const result = await updateCommunityPost(postId, trimmedTitle, trimmedBody)
    setEditSaving(false)

    if (listOwnerRef.current !== ownerAtStart) {
      return
    }

    if (!result.ok) {
      setEditError(result.message ?? '게시글 수정에 실패했습니다.')
      return
    }

    onPostUpdated(result.data)
    cancelEdit()
  }

  async function handleDelete(postId: number) {
    if (deletingId !== null) return
    if (!window.confirm('이 공개 글을 삭제할까요?')) {
      return
    }

    const ownerAtStart = listOwnerRef.current
    if (ownerAtStart === null) {
      onAuthCleared()
      return
    }

    setDeletingId(postId)
    if (editingId !== postId) {
      setEditError(null)
    }

    const result = await deleteCommunityPost(postId)
    setDeletingId(null)

    if (listOwnerRef.current !== ownerAtStart) {
      return
    }

    if (!result.ok) {
      setEditError(result.message ?? '게시글 삭제에 실패했습니다.')
      return
    }

    if (editingId === postId) {
      cancelEdit()
    }
    onPostRemoved(postId)
    setCommentsByPostId((prev) => {
      const next = { ...prev }
      delete next[postId]
      return next
    })
    if (expandedCommentsPostId === postId) {
      setExpandedCommentsPostId(null)
    }
  }

  const isOwnComment = (comment: CommunityPostCommentResponse) =>
    !comment.deleted && authUser !== null && comment.authorUserId === authUser.id

  function renderCommentNode(postId: number, node: CommentTreeNode, depth: number): ReactNode {
    const comment = node
    return (
      <li
        key={comment.id}
        id={`community-comment-${comment.id}`}
        className="post-comments__item post-comments__item--nested"
        style={{ ['--reply-depth' as string]: depth } as CSSProperties}
      >
        {editingCommentId === comment.id ? (
          <>
            {!comment.deleted && (
              <p className="post-comments__meta">
                {comment.authorDisplayName} · {formatCreatedAt(comment.createdAt)}
              </p>
            )}
            <label className="field-label" htmlFor={`edit-comment-${comment.id}`}>
              댓글 수정
            </label>
            <textarea
              id={`edit-comment-${comment.id}`}
              className="field"
              rows={3}
              value={editCommentBody}
              onChange={(e: ChangeEvent<HTMLTextAreaElement>) => {
                setEditCommentBody(e.target.value)
                setCommentsError(null)
              }}
              disabled={commentEditSaving}
            />
            <div className="btn-row btn-row--start">
              <button
                type="button"
                className="btn btn-primary btn--compact"
                onClick={() => void handleCommentSave(comment.id, postId)}
                disabled={commentEditSaving || !editCommentBody.trim()}
              >
                {commentEditSaving ? '저장 중…' : '저장'}
              </button>
              <button
                type="button"
                className="btn btn-secondary btn--compact"
                onClick={cancelCommentEdit}
                disabled={commentEditSaving}
              >
                취소
              </button>
            </div>
          </>
        ) : (
          <>
            {!comment.deleted ? (
              <p className="post-comments__meta">
                {comment.authorDisplayName} · {formatCreatedAt(comment.createdAt)}
              </p>
            ) : (
              <p className="post-comments__meta">{formatCreatedAt(comment.createdAt)}</p>
            )}
            <p
              className={
                comment.deleted ? 'post-comments__body post-comments__body--deleted' : 'post-comments__body'
              }
            >
              {comment.body}
            </p>
            <div className="btn-row btn-row--start">
              {authUser !== null && !comment.deleted && (
                <button
                  type="button"
                  className="btn btn-secondary btn--compact"
                  onClick={() => startReply(postId, comment)}
                  disabled={
                    editingCommentId !== null ||
                    deletingCommentId === comment.id ||
                    editingId !== null ||
                    replySubmittingParentId !== null
                  }
                >
                  답글
                </button>
              )}
              {isOwnComment(comment) && (
                <>
                  <button
                    type="button"
                    className="btn btn-secondary btn--compact"
                    onClick={() => startCommentEdit(comment)}
                    disabled={
                      editingCommentId !== null ||
                      deletingCommentId === comment.id ||
                      editingId !== null ||
                      replyingTo !== null
                    }
                  >
                    수정
                  </button>
                  <button
                    type="button"
                    className="btn btn-ghost btn--compact"
                    onClick={() => void handleCommentDelete(comment.id, postId)}
                    disabled={
                      deletingCommentId === comment.id ||
                      editingCommentId !== null ||
                      editingId !== null ||
                      replyingTo !== null
                    }
                  >
                    {deletingCommentId === comment.id ? '삭제 중…' : '삭제'}
                  </button>
                </>
              )}
            </div>
            {authUser !== null &&
              replyingTo?.postId === postId &&
              replyingTo.parentId === comment.id && (
                <div className="post-comments__reply-form">
                  <p className="post-comments__reply-to">{replyingTo.displayName}에게 답글</p>
                  <label className="field-label" htmlFor={`reply-body-${comment.id}`}>
                    답글 작성
                  </label>
                  <textarea
                    id={`reply-body-${comment.id}`}
                    className="field"
                    rows={3}
                    value={replyDraft}
                    onChange={(e: ChangeEvent<HTMLTextAreaElement>) => {
                      setReplyDraft(e.target.value)
                      setCommentsError(null)
                    }}
                    disabled={replySubmittingParentId === comment.id}
                  />
                  <div className="btn-row btn-row--start">
                    <button
                      type="button"
                      className="btn btn-primary btn--compact"
                      onClick={() => void handleReplySubmit(postId, comment.id)}
                      disabled={
                        replySubmittingParentId === comment.id || !replyDraft.trim()
                      }
                    >
                      {replySubmittingParentId === comment.id ? '등록 중…' : '답글 등록'}
                    </button>
                    <button
                      type="button"
                      className="btn btn-secondary btn--compact"
                      onClick={cancelReply}
                      disabled={replySubmittingParentId === comment.id}
                    >
                      취소
                    </button>
                  </div>
                </div>
              )}
          </>
        )}
        {node.children.length > 0 && (
          <ul className="post-comments__list post-comments__list--thread">
            {node.children.map((child) => renderCommentNode(postId, child, depth + 1))}
          </ul>
        )}
      </li>
    )
  }

  const isOwnPost = (post: CommunityPostResponse) =>
    authUser !== null && post.authorUserId === authUser.id

  async function handleRecommendToggle(post: CommunityPostResponse) {
    if (recommendingPostId !== null) return
    const ownerAtStart = listOwnerRef.current
    if (ownerAtStart === null) {
      onAuthCleared()
      return
    }

    setRecommendingPostId(post.id)
    const result = post.recommendedByMe
      ? await cancelCommunityPostRecommend(post.id)
      : await recommendCommunityPost(post.id)
    setRecommendingPostId(null)

    if (listOwnerRef.current !== ownerAtStart) {
      return
    }

    if (!result.ok) {
      setEditError(result.message ?? '추천 처리에 실패했습니다.')
      return
    }

    const recommendCount = post.recommendedByMe
      ? Math.max(0, post.recommendCount - 1)
      : post.recommendCount + 1
    onPostUpdated({
      ...post,
      recommendCount,
      recommendedByMe: !post.recommendedByMe,
    })
  }

  return (
    <>
      {editError && editingId === null && (
        <p className="alert alert--error" role="alert">
          {editError}
        </p>
      )}
      {commentsError && (
        <p className="alert alert--error" role="alert">
          {commentsError}
        </p>
      )}
      {(listHasMoreNewer || listLoadNewerLoading) && (
        <div
          ref={loadNewerSentinelRef}
          className="community-feed__load-newer"
          aria-hidden={!listHasMoreNewer}
        >
          {listLoadNewerLoading && <p className="status-muted">더 최신 글 불러오는 중…</p>}
        </div>
      )}
      <ul className="post-list">
        {posts.map((post) => (
          <li key={post.id} id={`community-post-${post.id}`} className="post-item">
            {editingId === post.id ? (
              <>
                <span className="emotion-badge">편집 중</span>
                <label className="field-label" htmlFor={`edit-title-${post.id}`}>
                  제목
                </label>
                <input
                  id={`edit-title-${post.id}`}
                  className="field"
                  type="text"
                  maxLength={200}
                  value={editTitle}
                  onChange={(e: ChangeEvent<HTMLInputElement>) => {
                    setEditTitle(e.target.value)
                    setEditError(null)
                  }}
                  disabled={editSaving}
                />
                <label className="field-label" htmlFor={`edit-body-${post.id}`}>
                  본문
                </label>
                <textarea
                  id={`edit-body-${post.id}`}
                  className="field"
                  value={editBody}
                  onChange={(e: ChangeEvent<HTMLTextAreaElement>) => {
                    setEditBody(e.target.value)
                    setEditError(null)
                  }}
                  rows={5}
                  disabled={editSaving}
                />
                {editError && (
                  <p className="alert alert--error" role="alert">
                    {editError}
                  </p>
                )}
                <div className="btn-row btn-row--start">
                  <button
                    type="button"
                    className="btn btn-primary"
                    onClick={() => void handleEditSave(post.id)}
                    disabled={editSaving || !editTitle.trim() || !editBody.trim()}
                  >
                    {editSaving ? '저장 중…' : '저장'}
                  </button>
                  <button type="button" className="btn btn-secondary" onClick={cancelEdit} disabled={editSaving}>
                    취소
                  </button>
                </div>
              </>
            ) : (
              <>
                <h3 className="post-title">{post.title}</h3>
                <p className="post-meta">
                  {post.authorDisplayName} · {formatCreatedAt(post.createdAt)}
                </p>
                <p className="post-body">{post.body}</p>
                {post.imageViewUrl && (
                  <img
                    src={post.imageViewUrl}
                    alt={`${post.title} 첨부 사진`}
                    className="post-image"
                    loading="lazy"
                  />
                )}
                <div className="post-recommend" aria-label={`추천 ${post.recommendCount}개`}>
                  <span className="post-recommend__count">추천 {post.recommendCount}</span>
                  {authUser !== null && (
                    <button
                      type="button"
                      className={
                        post.recommendedByMe
                          ? 'btn btn-primary btn--compact post-recommend__toggle'
                          : 'btn btn-secondary btn--compact post-recommend__toggle'
                      }
                      aria-pressed={post.recommendedByMe}
                      disabled={
                        recommendingPostId === post.id ||
                        deletingId === post.id ||
                        editingId !== null
                      }
                      onClick={() => void handleRecommendToggle(post)}
                    >
                      {recommendingPostId === post.id
                        ? '처리 중…'
                        : post.recommendedByMe
                          ? '추천 취소'
                          : '추천'}
                    </button>
                  )}
                </div>
                <div className="btn-row btn-row--start post-item__actions">
                  <button
                    type="button"
                    className="btn btn-secondary"
                    onClick={() => void toggleComments(post.id)}
                    disabled={deletingId === post.id || editingId !== null}
                    aria-expanded={expandedCommentsPostId === post.id}
                  >
                    {expandedCommentsPostId === post.id ? '댓글 접기' : '댓글'}
                  </button>
                </div>
                {expandedCommentsPostId === post.id && (
                  <section className="post-comments" aria-label={`${post.title} 댓글`}>
                    <h4 className="post-comments__heading">
                      <span className="post-comments__heading-label">댓글</span>
                      <span className="post-comments__heading-post">{post.title}</span>
                    </h4>
                    {commentsLoadingPostId === post.id && (
                      <p className="post-comments__status">댓글 불러오는 중…</p>
                    )}
                    {commentsLoadingPostId !== post.id && (
                      <ul className="post-comments__list">
                        {buildCommentTree(commentsByPostId[post.id] ?? []).map((node) =>
                          renderCommentNode(post.id, node, 0),
                        )}
                        {(commentsByPostId[post.id] ?? []).length === 0 && (
                          <li className="post-comments__empty">아직 댓글이 없습니다.</li>
                        )}
                      </ul>
                    )}
                    {authUser !== null && (
                      <div className="post-comments__form">
                        <label className="field-label" htmlFor={`comment-body-${post.id}`}>
                          댓글 작성
                        </label>
                        <textarea
                          id={`comment-body-${post.id}`}
                          className="field"
                          rows={3}
                          value={commentDraftByPostId[post.id] ?? ''}
                          onChange={(e: ChangeEvent<HTMLTextAreaElement>) => {
                            setCommentDraftByPostId((prev) => ({
                              ...prev,
                              [post.id]: e.target.value,
                            }))
                            setCommentsError(null)
                          }}
                          disabled={commentSubmittingPostId === post.id}
                        />
                        <button
                          type="button"
                          className="btn btn-primary"
                          onClick={() => void handleCommentSubmit(post.id)}
                          disabled={
                            commentSubmittingPostId === post.id ||
                            !(commentDraftByPostId[post.id] ?? '').trim()
                          }
                        >
                          {commentSubmittingPostId === post.id ? '등록 중…' : '댓글 등록'}
                        </button>
                      </div>
                    )}
                  </section>
                )}
                {isOwnPost(post) && (
                  <div className="btn-row btn-row--start post-item__actions">
                    <button
                      type="button"
                      className="btn btn-secondary"
                      onClick={() => startEdit(post)}
                      disabled={deletingId !== null || editingId !== null}
                    >
                      수정
                    </button>
                    <button
                      type="button"
                      className="btn btn-ghost"
                      onClick={() => void handleDelete(post.id)}
                      disabled={deletingId === post.id || editingId !== null}
                    >
                      {deletingId === post.id ? '삭제 중…' : '삭제'}
                    </button>
                  </div>
                )}
              </>
            )}
          </li>
        ))}
      </ul>
      {listHasMore && (
        <div className="btn-row btn-row--center">
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => onLoadMore()}
            disabled={listLoadMoreLoading}
          >
            {listLoadMoreLoading ? '불러오는 중…' : '더보기'}
          </button>
        </div>
      )}
    </>
  )
}