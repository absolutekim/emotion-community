import { useCallback, useEffect, useMemo, useRef, useState, type FormEvent } from 'react'
import { useSearchParams } from 'react-router-dom'
import { parseCommunityFocusSearchParams } from './communityFocus.ts'
import {
  abandonCommunityPostImageUpload,
  COMMUNITY_POST_IMAGE_MAX_BYTES,
  createCommunityPost,
  fetchCommunityPostsPage,
  requestCommunityPostImageUpload,
  uploadCommunityPostImageToS3,
  type CommunityPostResponse,
} from './api/community.ts'
import { communityImageUploadUserMessage } from './communityImageUpload.ts'
import CommunityPostListSection from './CommunityPostListSection.tsx'
import type { UserResponse } from './api/auth.ts'

type CommunityPageProps = {
  authUser: UserResponse | null
}

export default function CommunityPage({ authUser }: CommunityPageProps) {
  const [searchParams] = useSearchParams()
  const focusTarget = useMemo(
    () => parseCommunityFocusSearchParams(searchParams),
    [searchParams],
  )

  const [posts, setPosts] = useState<CommunityPostResponse[]>([])
  const [listLoading, setListLoading] = useState(true)
  const [listHasMore, setListHasMore] = useState(false)
  const [listHasMoreNewer, setListHasMoreNewer] = useState(false)
  const [listLoadMoreLoading, setListLoadMoreLoading] = useState(false)
  const [listLoadNewerLoading, setListLoadNewerLoading] = useState(false)
  const [listError, setListError] = useState<string | null>(null)

  const [title, setTitle] = useState('')
  const [body, setBody] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [imageFile, setImageFile] = useState<File | null>(null)
  const [imagePreviewUrl, setImagePreviewUrl] = useState<string | null>(null)
  const [pendingUploadId, setPendingUploadId] = useState<number | null>(null)
  const [imageUploading, setImageUploading] = useState(false)

  const listRevisionRef = useRef(0)
  const listOwnerRef = useRef<number | null>(null)
  const pendingFocusPostIdRef = useRef<number | null>(null)

  const loadFirstPage = useCallback(async (aroundPostId?: number) => {
    const revision = listRevisionRef.current
    setListLoading(true)
    setListError(null)
    setPosts([])
    setListHasMore(false)
    setListHasMoreNewer(false)

    const result = await fetchCommunityPostsPage(
      aroundPostId != null ? { aroundPostId } : undefined,
    )
    if (revision !== listRevisionRef.current) {
      return
    }
    setListLoading(false)

    if (!result.ok) {
      setListError('공개 글 목록을 불러올 수 없습니다.')
      return
    }
    setPosts(result.data.items)
    setListHasMore(result.data.hasMore)
    setListHasMoreNewer(result.data.hasMoreNewer === true)
  }, [])

  useEffect(() => {
    listRevisionRef.current += 1
    const focusPostId = focusTarget?.postId ?? null
    pendingFocusPostIdRef.current = focusPostId
    void loadFirstPage(focusPostId ?? undefined)
  }, [focusTarget?.postId, loadFirstPage])

  const loadMorePosts = useCallback(async () => {
    if (!listHasMore || listLoadMoreLoading || posts.length === 0) {
      return
    }
    const revision = listRevisionRef.current
    const last = posts[posts.length - 1]
    setListLoadMoreLoading(true)
    const result = await fetchCommunityPostsPage({
      cursor: { cursorCreatedAt: last.createdAt, cursorId: last.id },
    })
    setListLoadMoreLoading(false)
    if (revision !== listRevisionRef.current) {
      return
    }
    if (!result.ok) {
      return
    }
    setPosts((prev) => {
      const existing = new Set(prev.map((item) => item.id))
      const appended = result.data.items.filter((item) => !existing.has(item.id))
      return [...prev, ...appended]
    })
    setListHasMore(result.data.hasMore)
  }, [listHasMore, listLoadMoreLoading, posts])

  const loadNewerPosts = useCallback(async () => {
    if (!listHasMoreNewer || listLoadNewerLoading || posts.length === 0) {
      return
    }
    const revision = listRevisionRef.current
    const first = posts[0]
    const prevScrollHeight = document.documentElement.scrollHeight
    const prevScrollTop = window.scrollY
    setListLoadNewerLoading(true)
    const result = await fetchCommunityPostsPage({
      newerCursor: { cursorCreatedAt: first.createdAt, cursorId: first.id },
    })
    setListLoadNewerLoading(false)
    if (revision !== listRevisionRef.current) {
      return
    }
    if (!result.ok) {
      return
    }
    setPosts((prev) => {
      const existing = new Set(prev.map((item) => item.id))
      const prepended = result.data.items.filter((item) => !existing.has(item.id))
      if (prepended.length === 0) {
        return prev
      }
      return [...prepended, ...prev]
    })
    const moreNewer = result.data.hasMoreNewer ?? result.data.hasMore
    setListHasMoreNewer(moreNewer)
    requestAnimationFrame(() => {
      const delta = document.documentElement.scrollHeight - prevScrollHeight
      if (delta > 0) {
        window.scrollTo(0, prevScrollTop + delta)
      }
    })
  }, [listHasMoreNewer, listLoadNewerLoading, posts])

  const clearPendingImage = useCallback(() => {
    if (imagePreviewUrl) {
      URL.revokeObjectURL(imagePreviewUrl)
    }
    setImageFile(null)
    setImagePreviewUrl(null)
    setPendingUploadId(null)
    setImageUploading(false)
  }, [imagePreviewUrl])

  const abandonPendingUpload = useCallback(
    (uploadId: number | null) => {
      if (uploadId !== null) {
        void abandonCommunityPostImageUpload(uploadId)
      }
    },
    [],
  )

  useEffect(() => {
    listOwnerRef.current = authUser?.id ?? null
    setTitle('')
    setBody('')
    setFormError(null)
    setSubmitting(false)
    abandonPendingUpload(pendingUploadId)
    clearPendingImage()
  }, [authUser?.id])

  useEffect(() => {
    return () => {
      if (imagePreviewUrl) {
        URL.revokeObjectURL(imagePreviewUrl)
      }
    }
  }, [imagePreviewUrl])

  async function handleImageChange(file: File | null) {
    abandonPendingUpload(pendingUploadId)
    clearPendingImage()
    if (!file) return

    if (file.type !== 'image/jpeg' && file.type !== 'image/png') {
      setFormError('JPEG 또는 PNG 이미지만 올릴 수 있습니다.')
      return
    }
    if (file.size > COMMUNITY_POST_IMAGE_MAX_BYTES) {
      setFormError('이미지는 최대 5MB까지 가능합니다.')
      return
    }

    setFormError(null)
    setImageFile(file)
    setImagePreviewUrl(URL.createObjectURL(file))
    setImageUploading(true)

    const req = await requestCommunityPostImageUpload(file.type, file.size)
    if (!req.ok) {
      setImageUploading(false)
      setFormError(req.message ?? '이미지 업로드 준비에 실패했습니다.')
      clearPendingImage()
      return
    }

    const uploaded = await uploadCommunityPostImageToS3(req.uploadUrl, file)
    setImageUploading(false)
    if (!uploaded.ok) {
      void abandonCommunityPostImageUpload(req.uploadId)
      setFormError(communityImageUploadUserMessage(uploaded))
      clearPendingImage()
      return
    }
    setPendingUploadId(req.uploadId)
  }

  function handleClearImage() {
    abandonPendingUpload(pendingUploadId)
    clearPendingImage()
    setFormError(null)
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    if (!authUser || submitting) return

    const trimmedTitle = title.trim()
    const trimmedBody = body.trim()
    if (!trimmedTitle || !trimmedBody) {
      setFormError('제목과 본문을 입력해 주세요.')
      return
    }
    if (imageFile && (imageUploading || pendingUploadId === null)) {
      setFormError('이미지 업로드가 끝날 때까지 기다려 주세요.')
      return
    }

    setSubmitting(true)
    setFormError(null)

    const result = await createCommunityPost(trimmedTitle, trimmedBody, pendingUploadId)
    setSubmitting(false)

    if (!result.ok) {
      abandonPendingUpload(pendingUploadId)
      setFormError(result.message ?? '게시글 작성에 실패했습니다.')
      if (pendingUploadId !== null) {
        clearPendingImage()
      }
      return
    }

    if (pendingFocusPostIdRef.current === null) {
      setPosts((prev) => {
        if (prev.some((post) => post.id === result.data.id)) {
          return prev
        }
        return [result.data, ...prev]
      })
    }
    setTitle('')
    setBody('')
    clearPendingImage()
  }

  return (
    <main className="app-main-inner page-community">
      <h1 className="page-title">커뮤니티</h1>

      <section className="card community-feed">
        <h2 className="section-title">공개 글</h2>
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
          <CommunityPostListSection
            posts={posts}
            listHasMore={listHasMore}
            listHasMoreNewer={listHasMoreNewer}
            listLoadMoreLoading={listLoadMoreLoading}
            listLoadNewerLoading={listLoadNewerLoading}
            onLoadMore={() => void loadMorePosts()}
            onLoadNewer={() => void loadNewerPosts()}
            authUser={authUser}
            listOwnerRef={listOwnerRef}
            focusTarget={focusTarget}
            onPostUpdated={(post) => {
              setPosts((prev) => prev.map((item) => (item.id === post.id ? post : item)))
            }}
            onPostRemoved={(id) => {
              setPosts((prev) => prev.filter((item) => item.id !== id))
            }}
            onAuthCleared={() => {
              listOwnerRef.current = null
            }}
          />
        )}
      </section>

      {authUser ? (
        <form className="card card--composer" onSubmit={(e) => void handleSubmit(e)}>
          <h2 className="section-title">글 올리기</h2>
          <label className="field-label" htmlFor="community-title">
            제목
          </label>
          <input
            id="community-title"
            className="field"
            type="text"
            maxLength={200}
            value={title}
            onChange={(e) => {
              setTitle(e.target.value)
              setFormError(null)
            }}
            disabled={submitting}
          />
          <label className="field-label" htmlFor="community-body">
            본문
          </label>
          <textarea
            id="community-body"
            className="field"
            value={body}
            onChange={(e) => {
              setBody(e.target.value)
              setFormError(null)
            }}
            rows={6}
            disabled={submitting}
          />
          <label className="field-label" htmlFor="community-image">
            사진 (선택, JPEG·PNG, 최대 5MB)
          </label>
          <input
            id="community-image"
            className="field field--file"
            type="file"
            accept="image/jpeg,image/png"
            disabled={submitting || imageUploading}
            onChange={(e) => {
              const file = e.target.files?.[0] ?? null
              void handleImageChange(file)
              e.target.value = ''
            }}
          />
          {imagePreviewUrl && (
            <div className="composer-image-preview">
              <img src={imagePreviewUrl} alt="첨부 미리보기" className="post-image post-image--preview" />
              <div className="btn-row btn-row--start">
                <button
                  type="button"
                  className="btn btn-secondary btn--compact"
                  onClick={handleClearImage}
                  disabled={submitting || imageUploading}
                >
                  사진 제거
                </button>
                {imageUploading && <span className="status-muted">이미지 업로드 중…</span>}
              </div>
            </div>
          )}
          {formError && (
            <p className="alert alert--error" role="alert">
              {formError}
            </p>
          )}
          <div className="btn-row">
            <button
              type="submit"
              className="btn btn-primary"
              disabled={submitting || imageUploading || !title.trim() || !body.trim()}
            >
              {submitting ? '올리는 중…' : '공개 글 올리기'}
            </button>
          </div>
        </form>
      ) : (
        <p className="community-hint">공개 글을 올리려면 로그인해 주세요.</p>
      )}
    </main>
  )
}