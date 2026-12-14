import { useEffect, useState, type ChangeEvent } from 'react'
import type { UserResponse } from './api/auth.ts'
import {
  abandonProfileAvatarUpload,
  attachProfileAvatar,
  PROFILE_AVATAR_MAX_BYTES,
  removeProfileAvatar,
  requestProfileAvatarUpload,
  uploadProfileAvatarToS3,
} from './api/profileAvatar.ts'
import { communityImageUploadUserMessage } from './communityImageUpload.ts'
import { handleProfileApiFailure } from './profileApiFailure.ts'

type ProfileAvatarUploadProps = {
  authUser: UserResponse
  onAuthUserChange: (user: UserResponse) => void
  onProtectedAuthLost: () => void
}

export default function ProfileAvatarUpload({
  authUser,
  onAuthUserChange,
  onProtectedAuthLost,
}: ProfileAvatarUploadProps) {
  const [previewUrl, setPreviewUrl] = useState<string | null>(authUser.avatarViewUrl ?? null)
  const [uploading, setUploading] = useState(false)
  const [removing, setRemoving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    setPreviewUrl(authUser.avatarViewUrl ?? null)
    setError(null)
  }, [authUser.id, authUser.avatarViewUrl])

  useEffect(() => {
    return () => {
      if (previewUrl && previewUrl.startsWith('blob:')) {
        URL.revokeObjectURL(previewUrl)
      }
    }
  }, [previewUrl])

  async function handleFileChange(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0] ?? null
    event.target.value = ''
    setError(null)

    if (!file) {
      return
    }
    if (file.type !== 'image/jpeg' && file.type !== 'image/png') {
      setError('JPEG 또는 PNG 이미지만 올릴 수 있습니다.')
      return
    }
    if (file.size > PROFILE_AVATAR_MAX_BYTES) {
      setError('이미지는 최대 5MB까지 가능합니다.')
      return
    }

    if (previewUrl?.startsWith('blob:')) {
      URL.revokeObjectURL(previewUrl)
    }
    setPreviewUrl(URL.createObjectURL(file))
    setUploading(true)

    const req = await requestProfileAvatarUpload(file.type, file.size)
    if (!req.ok) {
      setUploading(false)
      if (await handleProfileApiFailure(req, onProtectedAuthLost)) {
        return
      }
      setError(req.message ?? '프로필 사진 업로드 준비에 실패했습니다.')
      setPreviewUrl(authUser.avatarViewUrl ?? null)
      return
    }

    const uploaded = await uploadProfileAvatarToS3(req.uploadUrl, file)
    if (!uploaded.ok) {
      void abandonProfileAvatarUpload(req.uploadId)
      setUploading(false)
      setError(communityImageUploadUserMessage(uploaded))
      setPreviewUrl(authUser.avatarViewUrl ?? null)
      return
    }

    const attached = await attachProfileAvatar(req.uploadId)
    setUploading(false)
    if (!attached.ok) {
      void abandonProfileAvatarUpload(req.uploadId)
      if (await handleProfileApiFailure(attached, onProtectedAuthLost)) {
        return
      }
      setError(attached.message ?? '프로필 사진 저장에 실패했습니다.')
      setPreviewUrl(authUser.avatarViewUrl ?? null)
      return
    }

    onAuthUserChange(attached.data)
    setPreviewUrl(attached.data.avatarViewUrl ?? null)
  }

  async function handleRemove() {
    if (removing || uploading) return
    setRemoving(true)
    setError(null)
    const result = await removeProfileAvatar()
    setRemoving(false)
    if (!result.ok) {
      if (await handleProfileApiFailure(result, onProtectedAuthLost)) {
        return
      }
      setError(result.message ?? '프로필 사진 삭제에 실패했습니다.')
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
    <div className="account-settings__panel card card--avatar">
      <h2 className="card__title">프로필 사진</h2>
      <p className="status-muted composer-hint">
        커뮤니티 글·댓글 옆에 표시됩니다. JPEG 또는 PNG, 최대 5MB.
      </p>
      <div className="profile-avatar-row">
        {previewUrl ? (
          <img className="profile-avatar-row__img" src={previewUrl} alt="프로필 사진 미리보기" />
        ) : (
          <span className="profile-avatar-row__placeholder" aria-hidden>
            사진 없음
          </span>
        )}
        <div className="btn-row btn-row--start">
          <label className="btn btn-secondary">
            {uploading ? '업로드 중…' : '사진 선택'}
            <input
              type="file"
              accept="image/jpeg,image/png"
              hidden
              disabled={busy}
              onChange={(e) => void handleFileChange(e)}
            />
          </label>
          {(authUser.avatarViewUrl || previewUrl) && !uploading && (
            <button
              type="button"
              className="btn btn-ghost"
              disabled={busy || !authUser.avatarViewUrl}
              onClick={() => void handleRemove()}
            >
              {removing ? '삭제 중…' : '사진 제거'}
            </button>
          )}
        </div>
      </div>
      {error && (
        <p className="alert alert--error" role="alert">
          {error}
        </p>
      )}
    </div>
  )
}