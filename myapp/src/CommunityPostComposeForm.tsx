import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { flushSync } from 'react-dom'
import {
  abandonCommunityPostImageUpload,
  COMMUNITY_POST_IMAGE_MAX_BYTES,
  createCommunityPost,
  requestCommunityPostImageUpload,
  uploadCommunityPostImageToS3,
  type CommunityPostResponse,
} from './api/community.ts'
import { communityImageUploadUserMessage } from './communityImageUpload.ts'
import { handleProtectedApiFailure } from './authProtectedApi.ts'
import {
  stashCommunityComposeDraft,
  takeCommunityComposeDraftForUser,
} from './authComposerDraftStore.ts'
import {
  hasCommunityPostComposeAttachment,
  isCommunityPostComposeDirty,
} from './unsavedComposeDirty.ts'
import { useRequestLeave, useUnsavedComposeGuard } from './useUnsavedComposeGuard.ts'

type Props = {
  authUserId: number
  disabled?: boolean
  onCancel: () => void
  onSuccess: (post: CommunityPostResponse) => void
  onProtectedAuthLost: () => void
}

export default function CommunityPostComposeForm({
  authUserId,
  disabled,
  onCancel,
  onSuccess,
  onProtectedAuthLost,
}: Props) {
  const [title, setTitle] = useState('')
  const [body, setBody] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [imageFile, setImageFile] = useState<File | null>(null)
  const [imagePreviewUrl, setImagePreviewUrl] = useState<string | null>(null)
  const [pendingUploadId, setPendingUploadId] = useState<number | null>(null)
  const [imageUploading, setImageUploading] = useState(false)
  const requestLeave = useRequestLeave()
  const formMountedRef = useRef(true)

  const clearPendingImage = useCallback(() => {
    if (imagePreviewUrl) {
      URL.revokeObjectURL(imagePreviewUrl)
    }
    setImageFile(null)
    setImagePreviewUrl(null)
    setPendingUploadId(null)
    setImageUploading(false)
  }, [imagePreviewUrl])

  const abandonPendingUpload = useCallback((uploadId: number | null) => {
    if (uploadId !== null) {
      void abandonCommunityPostImageUpload(uploadId)
    }
  }, [])

  useEffect(() => {
    const restored = takeCommunityComposeDraftForUser(authUserId)
    if (restored) {
      setTitle(restored.title)
      setBody(restored.body)
    }
  }, [authUserId])

  useEffect(() => {
    formMountedRef.current = true
    return () => {
      formMountedRef.current = false
      stashCommunityComposeDraft(authUserId, title, body)
      if (imagePreviewUrl) {
        URL.revokeObjectURL(imagePreviewUrl)
      }
    }
  }, [authUserId, title, body, imagePreviewUrl])

  const discardCompose = useCallback(() => {
    abandonPendingUpload(pendingUploadId)
    clearPendingImage()
    setTitle('')
    setBody('')
    setFormError(null)
  }, [abandonPendingUpload, clearPendingImage, pendingUploadId])

  const hasAttachment = hasCommunityPostComposeAttachment(
    imageFile,
    imagePreviewUrl,
    pendingUploadId,
  )
  const composeDirty = isCommunityPostComposeDirty(title, body, hasAttachment)
  useUnsavedComposeGuard('community-post-compose', composeDirty, discardCompose)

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
      if (await handleProtectedApiFailure(req.status, req.message ?? null)) {
        onProtectedAuthLost()
        return
      }
      setFormError(req.message ?? '이미지 업로드 준비에 실패했습니다.')
      if (!formMountedRef.current) return
      clearPendingImage()
      return
    }

    const uploaded = await uploadCommunityPostImageToS3(req.uploadUrl, file)
    setImageUploading(false)
    if (!formMountedRef.current) {
      if (uploaded.ok) {
        void abandonCommunityPostImageUpload(req.uploadId)
      }
      return
    }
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

  function handleCancelClick() {
    requestLeave(onCancel)
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    if (disabled || submitting) return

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
      if (await handleProtectedApiFailure(result.status, result.message ?? null)) {
        onProtectedAuthLost()
        return
      }
      setFormError(result.message ?? '게시글 작성에 실패했습니다.')
      return
    }

    flushSync(() => {
      clearPendingImage()
      setTitle('')
      setBody('')
      setFormError(null)
    })
    onSuccess(result.data)
  }

  const busy = submitting || imageUploading || Boolean(disabled)

  return (
    <form className="community-compose-form" onSubmit={(e) => void handleSubmit(e)}>
      <div className="community-compose-form__main">
        <label className="field-label" htmlFor="community-title">
          제목
        </label>
        <input
          id="community-title"
          className="field field--compose-title"
          type="text"
          maxLength={200}
          value={title}
          onChange={(e) => {
            setTitle(e.target.value)
            setFormError(null)
          }}
          disabled={busy}
        />
        <label className="field-label" htmlFor="community-body">
          본문
        </label>
        <textarea
          id="community-body"
          className="field field--compose-body"
          value={body}
          onChange={(e) => {
            setBody(e.target.value)
            setFormError(null)
          }}
          rows={8}
          disabled={busy}
        />
      </div>

      <div className="community-compose-form__attach">
        <label className="field-label field-label--subtle" htmlFor="community-image">
          사진 (선택, JPEG·PNG, 최대 5MB)
        </label>
        <input
          id="community-image"
          className="field field--file field--compose-file"
          type="file"
          accept="image/jpeg,image/png"
          disabled={busy}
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
                className="btn btn-ghost btn--compact"
                onClick={handleClearImage}
                disabled={busy}
              >
                사진 제거
              </button>
              {imageUploading && <span className="status-muted">이미지 업로드 중…</span>}
            </div>
          </div>
        )}
      </div>

      {formError && (
        <p className="alert alert--error" role="alert">
          {formError}
        </p>
      )}

      <div className="community-compose-form__actions">
        <button
          type="submit"
          className="btn btn-primary btn--compose-submit"
          disabled={busy || !title.trim() || !body.trim()}
        >
          {submitting ? '올리는 중…' : '공개 글 올리기'}
        </button>
        <button
          type="button"
          className="btn btn-secondary btn--compose-cancel"
          onClick={handleCancelClick}
          disabled={submitting}
        >
          취소
        </button>
      </div>
    </form>
  )
}