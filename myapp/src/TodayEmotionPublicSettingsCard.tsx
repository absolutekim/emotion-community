import { useState } from 'react'
import type { UserResponse } from './api/auth.ts'
import { updateTodayEmotionPublic } from './api/auth.ts'
import { handleProfileApiFailure } from './profileApiFailure.ts'

type TodayEmotionPublicSettingsCardProps = {
  authUser: UserResponse
  onAuthUserChange: (user: UserResponse) => void
  onProtectedAuthLost: () => void
}

export default function TodayEmotionPublicSettingsCard({
  authUser,
  onAuthUserChange,
  onProtectedAuthLost,
}: TodayEmotionPublicSettingsCardProps) {
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function handleToggle(enabled: boolean) {
    if (saving || enabled === authUser.todayEmotionPublic) {
      return
    }
    setSaving(true)
    setError(null)
    const result = await updateTodayEmotionPublic(enabled)
    setSaving(false)
    if (!result.ok) {
      if (await handleProfileApiFailure(result, onProtectedAuthLost)) {
        return
      }
      setError(result.message ?? '설정 저장에 실패했습니다.')
      return
    }
    onAuthUserChange(result.data)
  }

  return (
    <div className="card card--settings">
      <h2 className="card__title">오늘의 감정 공개</h2>
      <p className="status-muted settings-hint">
        켜면 커뮤니티에서 닉네임 아래에 오늘(한국 시간) 저장한 일기의 감정만 보여 줍니다. 일기
        본문은 공개되지 않습니다. 로그인하지 않은 방문자도 목록·상세·댓글을 볼 때 이 감정 표시를
        확인할 수 있습니다.
      </p>
      <label className="toggle-row">
        <input
          type="checkbox"
          checked={authUser.todayEmotionPublic}
          disabled={saving}
          onChange={(event) => void handleToggle(event.target.checked)}
        />
        <span>커뮤니티에 오늘의 감정 표시</span>
      </label>
      {error && (
        <p className="alert alert--error" role="alert">
          {error}
        </p>
      )}
    </div>
  )
}