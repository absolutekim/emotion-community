import { useEffect, useState, type ChangeEvent } from 'react'
import type { UserResponse } from './api/auth.ts'
import {
  abandonProfileBackgroundUpload,
  attachProfileBackground,
  PROFILE_BACKGROUND_MAX_BYTES,
  removeProfileBackground,
  requestProfileBackgroundUpload,
  uploadProfileBackgroundToS3,
} from './api/profileBackground.ts'
import { communityImageUploadUserMessage } from './communityImageUpload.ts'
import { prepareProfileBackgroundFile } from './profileBackgroundImage.ts'
import { handleProfileApiFailure } from './profileApiFailure.ts'

type ProfileBackgroundUploadProps = {
  authUser: UserResponse
  onAuthUserChange: (user: UserResponse) => void
  onProtectedAuthLost: () => void
}

export default function ProfileBackgroundUpload({
  authUser,
  onAuthUserChange,
  onProtectedAuthLost,
}: ProfileBackgroundUploadProps) {
  const [previewUrl, setPreviewUrl] = useState<string | null>(authUser.backgroundViewUrl ?? null)
  const [uploading, setUploading] = useState(false)
  const [removing, setRemoving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    setPreviewUrl(authUser.backgroundViewUrl ?? null)
    setError(null)
  }, [authUser.id, authUser.backgroundViewUrl])

  useEffect(() => {
    return () => {
      if (previewUrl && previewUrl.startsWith('blob:')) {
        URL.revokeObjectURL(previewUrl)
      }
    }
  }, [previewUrl])

  async function handleFileChange(event: ChangeEvent<HTMLInputElement>) {
    const picked = event.target.files?.[0] ?? null
    event.target.value = ''
    setError(null)

    if (!picked) {
      return
    }
    if (picked.type !== 'image/jpeg' && picked.type !== 'image/png') {
      setError('JPEG 또는 PNG 이미지만 올릴 수 있습니다.')
      return
    }

    setUploading(true)
    let file: File
    try {
      file = await prepareProfileBackgroundFile(picked)
    } catch {
      setUploading(false)
      setError('이미지를 처리하지 못했습니다.')
      return
    }

    if (file.size > PROFILE_BACKGROUND_MAX_BYTES) {
      setUploading(false)
      setError('이미지는 최대 5MB까지 가능합니다.')
      return
    }

    if (previewUrl?.startsWith('blob:')) {
      URL.revokeObjectURL(previewUrl)
    }
    setPreviewUrl(URL.createObjectURL(file))

    const req = await requestProfileBackgroundUpload(file.type, file.size)
    if (!req.ok) {
      setUploading(false)
      if (await handleProfileApiFailure(req, onProtectedAuthLost)) {
        return
      }
      setError(req.message ?? '배경 이미지 업로드 준비에 실패했습니다.')
      setPreviewUrl(authUser.backgroundViewUrl ?? null)
      return
    }

    const uploaded = await uploadProfileBackgroundToS3(req.uploadUrl, file)
    if (!uploaded.ok) {
      void abandonProfileBackgroundUpload(req.uploadId)
      setUploading(false)
      setError(communityImageUploadUserMessage(uploaded))
      setPreviewUrl(authUser.backgroundViewUrl ?? null)
      return
    }

    const attached = await attachProfileBackground(req.uploadId)
    setUploading(false)
    if (!attached.ok) {
      void abandonProfileBackgroundUpload(req.uploadId)
      if (await handleProfileApiFailure(attached, onProtectedAuthLost)) {
        return
      }
      setError(attached.message ?? '배경 이미지 저장에 실패했습니다.')
      setPreviewUrl(authUser.backgroundViewUrl ?? null)
      return
    }

    onAuthUserChange(attached.data)
    setPreviewUrl(attached.data.backgroundViewUrl ?? null)
  }

  async function handleRemove() {
    if (removing || uploading) return
    setRemoving(true)
    setError(null)
    const result = await removeProfileBackground()
    setRemoving(false)
    if (!result.ok) {
      if (await handleProfileApiFailure(result, onProtectedAuthLost)) {
        return
      }
      setError(result.message ?? '배경 이미지 삭제에 실패했습니다.')
      return
    }
    onAuthUserChange(result.data)
    if (previewUrl?.startsWith('blob:')) {
      URL.revokeObjectURL(previewUrl)
    }
    setPreviewUrl(null)
  }

  const busy = uploading || removing

  return (
    <div className="account-settings__panel card card--profile-background">
      <h2 className="card__title">마이페이지 배경</h2>
      <p className="status-muted composer-hint">
        나만 보는 마이페이지 상단 배경입니다. JPEG 또는 PNG, 최대 5MB (긴 변 1920px로 맞춰 올립니다).
      </p>
      {previewUrl ? (
        <div className="profile-background-preview">
          <img
            className="profile-background-preview__img"
            src={previewUrl}
            alt="배경 미리보기"
          />
        </div>
      ) : (
        <div className="profile-background-preview profile-background-preview--empty" aria-hidden>
          기본 테마 그라데이션
        </div>
      )}
      <div className="btn-row btn-row--start profile-background-upload__actions">
        <label className="btn btn-secondary">
          {uploading ? '업로드 중…' : '배경 선택'}
          <input
            type="file"
            accept="image/jpeg,image/png"
            hidden
            disabled={busy}
            onChange={(e) => void handleFileChange(e)}
          />
        </label>
        {(authUser.backgroundViewUrl || previewUrl) && !uploading && (
          <button
            type="button"
            className="btn btn-ghost"
            disabled={busy || !authUser.backgroundViewUrl}
            onClick={() => void handleRemove()}
          >
            {removing ? '삭제 중…' : '배경 제거'}
          </button>
        )}
      </div>
      {error && (
        <p className="alert alert--error" role="alert">
          {error}
        </p>
      )}
    </div>
  )
}