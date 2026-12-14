import { useEffect, useState, type FormEvent } from 'react'
import { updateNickname, type UserResponse } from './api/auth.ts'
import { NICKNAME_MAX, normalizeNickname, validateNickname } from './nicknameValidation.ts'
import { handleProfileApiFailure } from './profileApiFailure.ts'

type NicknameSettingsCardProps = {
  authUser: UserResponse
  onAuthUserChange: (user: UserResponse) => void
  onProtectedAuthLost: () => void
}

export default function NicknameSettingsCard({
  authUser,
  onAuthUserChange,
  onProtectedAuthLost,
}: NicknameSettingsCardProps) {
  const [nickname, setNickname] = useState(authUser.nickname ?? '')
  const [fieldError, setFieldError] = useState<string | null>(null)
  const [formError, setFormError] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    setNickname(authUser.nickname ?? '')
    setFieldError(null)
    setFormError(null)
  }, [authUser.id, authUser.nickname])

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (saving) return

    const validationError = validateNickname(nickname)
    if (validationError) {
      setFieldError(validationError)
      setFormError(null)
      return
    }

    setSaving(true)
    setFieldError(null)
    setFormError(null)

    const result = await updateNickname(normalizeNickname(nickname))
    setSaving(false)

    if (result.ok) {
      onAuthUserChange(result.data)
      return
    }
    if (await handleProfileApiFailure(result, onProtectedAuthLost)) {
      return
    }
    setFormError(result.message ?? '닉네임 저장에 실패했습니다.')
  }

  const unset = !authUser.nickname?.trim()

  return (
    <div className="account-settings__panel card card--nickname">
      <h2 className="card__title">닉네임</h2>
      <p className="status-muted composer-hint">
        커뮤니티 글·댓글에 표시되는 이름이에요.{' '}
        {unset ? '아직 설정하지 않으면 공개 화면에는 「회원」으로 보여요.' : '바꾸면 이전 글·댓글에도 새 닉네임이 반영돼요.'}
      </p>
      <form onSubmit={(e) => void handleSubmit(e)}>
        <label className="field-label" htmlFor="profile-nickname">
          닉네임 (2–20자)
        </label>
        <input
          id="profile-nickname"
          className="field"
          type="text"
          maxLength={NICKNAME_MAX}
          value={nickname}
          onChange={(e) => setNickname(e.target.value)}
          disabled={saving}
          autoComplete="nickname"
        />
        {fieldError && (
          <p className="alert alert--error" role="alert">
            {fieldError}
          </p>
        )}
        {formError && (
          <p className="alert alert--error" role="alert">
            {formError}
          </p>
        )}
        <div className="btn-row btn-row--start">
          <button type="submit" className="btn btn-secondary" disabled={saving}>
            {saving ? '저장 중…' : unset ? '닉네임 설정' : '닉네임 저장'}
          </button>
        </div>
      </form>
    </div>
  )
}