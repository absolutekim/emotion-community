import { useCallback, useEffect, useRef, useState } from 'react'
import type { UserResponse } from './api/auth.ts'
import { AuthorTodayEmotionLine } from './authorTodayEmotionDisplay.tsx'
import AccountSettingsPanel from './AccountSettingsPanel.tsx'
import ProfileEditPanel from './ProfileEditPanel.tsx'
import { fetchSelfTodayEmotionForDisplay } from './selfTodayEmotion.ts'
import { useKoreaDayRefresh } from './useKoreaDayRefresh.ts'

type MypageProfileHeroProps = {
  authUser: UserResponse
  onAuthUserChange: (user: UserResponse) => void
  onProtectedAuthLost: () => void
  onPasswordChangeSuccess: () => void
  onWithdrawSuccess: () => void
  /** Bump when diary list / calendar changes so today's emotion refreshes. */
  todayEmotionRefreshToken?: number
}

function displayName(authUser: UserResponse): string {
  const nickname = authUser.nickname?.trim()
  return nickname && nickname.length > 0 ? nickname : authUser.loginId
}

export default function MypageProfileHero({
  authUser,
  onAuthUserChange,
  onProtectedAuthLost,
  onPasswordChangeSuccess,
  onWithdrawSuccess,
  todayEmotionRefreshToken = 0,
}: MypageProfileHeroProps) {
  const [editOpen, setEditOpen] = useState(false)
  const [accountOpen, setAccountOpen] = useState(false)
  const [selfTodayEmotion, setSelfTodayEmotion] = useState<string | undefined>(undefined)
  const [todayEmotionLoading, setTodayEmotionLoading] = useState(true)
  const [todayEmotionError, setTodayEmotionError] = useState<string | null>(null)
  const loadGenRef = useRef(0)

  useEffect(() => {
    setEditOpen(false)
    setAccountOpen(false)
  }, [authUser.id])

  const loadTodayEmotion = useCallback(async () => {
    const generation = ++loadGenRef.current
    const expectedUserId = authUser.id
    if (!authUser.todayEmotionPublic) {
      setTodayEmotionLoading(false)
      setTodayEmotionError(null)
      setSelfTodayEmotion(undefined)
      return
    }
    setTodayEmotionLoading(true)
    setTodayEmotionError(null)
    const result = await fetchSelfTodayEmotionForDisplay()
    if (generation !== loadGenRef.current || expectedUserId !== authUser.id) {
      return
    }
    setTodayEmotionLoading(false)
    if (!result.ok) {
      setSelfTodayEmotion(undefined)
      setTodayEmotionError('오늘의 감정을 불러올 수 없습니다.')
      return
    }
    setSelfTodayEmotion(result.display)
  }, [authUser.id])

  useEffect(() => {
    void loadTodayEmotion()
  }, [loadTodayEmotion, authUser.todayEmotionPublic, todayEmotionRefreshToken])

  useKoreaDayRefresh(() => {
    void loadTodayEmotion()
  })

  const backgroundUrl = authUser.backgroundViewUrl ?? null
  const avatarUrl = authUser.avatarViewUrl ?? null

  return (
    <>
      <section
        className="mypage-profile-hero"
        aria-label="내 프로필"
      >
        <div
          className={
            backgroundUrl
              ? 'mypage-profile-hero__backdrop'
              : 'mypage-profile-hero__backdrop mypage-profile-hero__backdrop--theme'
          }
          style={backgroundUrl ? { backgroundImage: `url(${backgroundUrl})` } : undefined}
        />
        <div className="mypage-profile-hero__scrim" aria-hidden />
        <div className="mypage-profile-hero__content">
          <div className="mypage-profile-hero__avatar-wrap">
            {avatarUrl ? (
              <img
                className="mypage-profile-hero__avatar"
                src={avatarUrl}
                alt=""
              />
            ) : (
              <span
                className="mypage-profile-hero__avatar mypage-profile-hero__avatar--placeholder"
                aria-hidden
              >
                <svg viewBox="0 0 24 24" focusable="false">
                  <circle cx="12" cy="8" r="4" fill="currentColor" opacity="0.35" />
                  <path d="M4 20c1.5-4 6-5 8-5s6.5 1 8 5" fill="currentColor" opacity="0.35" />
                </svg>
              </span>
            )}
          </div>
          <div className="mypage-profile-hero__meta">
            <h1 className="mypage-profile-hero__name">{displayName(authUser)}</h1>
            <div className="mypage-profile-hero__emotion">
              {todayEmotionError ? (
                <span className="mypage-profile-hero__emotion-error">
                  <span className="alert alert--error" role="alert">
                    {todayEmotionError}
                  </span>
                  <button
                    type="button"
                    className="btn btn-ghost btn--compact"
                    disabled={todayEmotionLoading}
                    onClick={() => void loadTodayEmotion()}
                  >
                    다시 시도
                  </button>
                </span>
              ) : !authUser.todayEmotionPublic ? null : todayEmotionLoading ? (
                <span className="status-muted">오늘의 감정 불러오는 중…</span>
              ) : (
                <AuthorTodayEmotionLine authorTodayEmotion={selfTodayEmotion} />
              )}
            </div>
          </div>
          <div className="mypage-profile-hero__actions">
            <button
              type="button"
              className="btn btn-ghost btn--compact btn--subtle"
              onClick={() => setEditOpen(true)}
            >
              프로필 편집
            </button>
            <button
              type="button"
              className="btn btn-ghost btn--compact btn--subtle"
              onClick={() => setAccountOpen(true)}
            >
              계정 설정
            </button>
          </div>
        </div>
      </section>
      <AccountSettingsPanel
        open={accountOpen}
        onClose={() => setAccountOpen(false)}
        onPasswordChangeSuccess={onPasswordChangeSuccess}
        onWithdrawSuccess={onWithdrawSuccess}
        onProtectedAuthLost={onProtectedAuthLost}
      />
      <ProfileEditPanel
        open={editOpen}
        onClose={() => setEditOpen(false)}
        authUser={authUser}
        onAuthUserChange={onAuthUserChange}
        onProtectedAuthLost={onProtectedAuthLost}
      />
    </>
  )
}