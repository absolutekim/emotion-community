import { useCallback, useEffect, useMemo, useRef, useState, type FormEvent } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { parseCommunityFocusSearchParams } from './communityFocus.ts'
import { COMMUNITY_PAGE_SIZE, parseCommunityPageParam } from './communityListPagination.ts'
import {
  abandonCommunityPostImageUpload,
  COMMUNITY_POST_IMAGE_MAX_BYTES,
  createCommunityPost,
  fetchCommunityPostsPage,
  requestCommunityPostImageUpload,
  uploadCommunityPostImageToS3,
  type CommunityPostSummaryResponse,
} from './api/community.ts'
import { communityImageUploadUserMessage } from './communityImageUpload.ts'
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

    if (listPage === 1) {
      const summary: CommunityPostSummaryResponse = {
        id: result.data.id,
        title: result.data.title,
      }
      setPosts((prev) => {
        if (prev.some((post) => post.id === summary.id)) {
          return prev
        }
        return [summary, ...prev].slice(0, COMMUNITY_PAGE_SIZE)
      })
    } else {
      setSearchParams({ page: '1' })
    }
    setTitle('')
    setBody('')
    clearPendingImage()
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