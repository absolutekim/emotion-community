import { useCallback, useEffect, useRef, useState, type ChangeEvent, type FormEvent } from 'react'
import { createDiary, fetchDiaryPage, type DiaryResponse } from './api/diaries.ts'
import DiaryEmotionCalendar from './DiaryEmotionCalendar.tsx'
import CommunityReplyNotificationsSection from './CommunityReplyNotificationsSection.tsx'
import MyCommunityActivitySection from './MyCommunityActivitySection.tsx'
import DiaryListSection from './DiaryListSection.tsx'
import type { UserResponse } from './api/auth.ts'
import { handleProtectedApiFailure } from './authProtectedApi.ts'
import {
  stashDiaryComposeDraft,
  takeDiaryComposeDraftForUser,
} from './authComposerDraftStore.ts'
import MypageProfileHero from './MypageProfileHero.tsx'
import {
  shouldDropStaleAnalyzeResult,
  shouldResetComposerOnUserSwitch,
} from './diaryComposerAuthBoundary.ts'
import { DIARY_CONTENT_MAX_CHARS } from './diaryContentLimits.ts'
import { messageForAnalyzeHttpError, readApiErrorMessage } from './emotionAnalyzeErrors.ts'
import EmotionAnimatedResultCard from './EmotionAnimatedResultCard.tsx'
import DiaryEmotionStats from './DiaryEmotionStats.tsx'
import { isDiaryComposeDirty } from './unsavedComposeDirty.ts'
import { useUnsavedComposeGuard } from './useUnsavedComposeGuard.ts'
import ReadFetchErrorPanel from './ReadFetchErrorPanel.tsx'

type DiaryPageProps = {
  authUser: UserResponse | null
  onAuthUserChange: (user: UserResponse) => void
  onProtectedAuthLost: () => void
  onPasswordChangeSuccess: () => void
  onWithdrawSuccess: () => void
  registerClear: (fn: () => void) => void
  registerStashDraft: (fn: () => void) => void
  onShowToast?: (message: string) => void
}

type AnalyzeEmotionRequest = {
  content: string
}

function parseEmotionFromResponse(data: unknown): string | null {
  if (typeof data !== 'object' || data === null) {
    return null
  }
  if (!('emotion' in data)) {
    return null
  }
  const emotion = (data as { emotion: unknown }).emotion
  if (typeof emotion !== 'string') {
    return null
  }
  return emotion
}

export default function DiaryPage({
  authUser,
  onAuthUserChange,
  onProtectedAuthLost,
  onPasswordChangeSuccess,
  onWithdrawSuccess,
  registerClear,
  registerStashDraft,
  onShowToast,
}: DiaryPageProps) {
  const [diaries, setDiaries] = useState<DiaryResponse[]>([])
  const [listLoading, setListLoading] = useState(false)
  const [listLoadError, setListLoadError] = useState<string | null>(null)
  const [listRetrying, setListRetrying] = useState(false)
  const listLoadRevisionRef = useRef(0)
  const [listHasMore, setListHasMore] = useState(false)
  const [listLoadMoreLoading, setListLoadMoreLoading] = useState(false)
  const [calendarRefresh, setCalendarRefresh] = useState(0)

  const [content, setContent] = useState('')
  const [resultVisible, setResultVisible] = useState(false)
  const [emotion, setEmotion] = useState<string | null>(null)
  const [loading, setLoading] = useState(false)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const contentRevisionRef = useRef(0)
  const [emotionPlayToken, setEmotionPlayToken] = useState(0)
  const listOwnerRef = useRef<number | null>(null)
  const authUserIdRef = useRef<number | null>(null)

  const stashDraftFromComposer = useCallback(() => {
    const userId = authUserIdRef.current
    if (userId === null) {
      return
    }
    stashDiaryComposeDraft(userId, content)
    setContent('')
    setResultVisible(false)
    setEmotion(null)
    setError(null)
    setLoading(false)
    setSaving(false)
    contentRevisionRef.current += 1
  }, [content])

  const clearDiary = useCallback(() => {
    setContent('')
    setResultVisible(false)
    setEmotion(null)
    setError(null)
    setLoading(false)
    setSaving(false)
    setDiaries([])
    setListHasMore(false)
    setListLoadMoreLoading(false)
    setCalendarRefresh((n) => n + 1)
    contentRevisionRef.current += 1
  }, [])

  const loadDiariesForUser = useCallback(async (userId: number) => {
    const ownerAtStart = userId
    const revision = ++listLoadRevisionRef.current
    listOwnerRef.current = userId
    setListLoading(true)
    setListLoadError(null)

    const result = await fetchDiaryPage()
    if (revision !== listLoadRevisionRef.current || listOwnerRef.current !== ownerAtStart) {
      return
    }
    setListLoading(false)
    setListRetrying(false)

    if (result.ok) {
      setDiaries(result.data.items)
      setListHasMore(result.data.hasMore)
      return
    }
    if (await handleProtectedApiFailure(result.status, null)) {
      onProtectedAuthLost()
      return
    }
    setDiaries([])
    setListHasMore(false)
    setListLoadError('일기 목록을 불러올 수 없습니다.')
  }, [onProtectedAuthLost])

  const loadMoreDiaries = useCallback(async () => {
    if (!listHasMore || listLoadMoreLoading || diaries.length === 0) {
      return
    }
    const ownerAtStart = listOwnerRef.current
    if (ownerAtStart === null) {
      return
    }
    const last = diaries[diaries.length - 1]
    setListLoadMoreLoading(true)
    const result = await fetchDiaryPage({
      cursor: { cursorCreatedAt: last.createdAt, cursorId: last.id },
    })
    setListLoadMoreLoading(false)
    if (listOwnerRef.current !== ownerAtStart) {
      return
    }
    if (!result.ok) {
      return
    }
    setDiaries((prev) => {
      const existing = new Set(prev.map((entry) => entry.id))
      const appended = result.data.items.filter((entry) => !existing.has(entry.id))
      return [...prev, ...appended]
    })
    setListHasMore(result.data.hasMore)
  }, [diaries, listHasMore, listLoadMoreLoading])

  useEffect(() => {
    registerClear(clearDiary)
  }, [clearDiary, registerClear])

  useEffect(() => {
    registerStashDraft(stashDraftFromComposer)
  }, [registerStashDraft, stashDraftFromComposer])

  useEffect(() => {
    const previousUserId = authUserIdRef.current
    const nextUserId = authUser?.id ?? null
    if (shouldResetComposerOnUserSwitch(previousUserId, nextUserId)) {
      setContent('')
      setResultVisible(false)
      setEmotion(null)
      setError(null)
      setLoading(false)
      setSaving(false)
      contentRevisionRef.current += 1
    }
    authUserIdRef.current = nextUserId
    listOwnerRef.current = nextUserId
    setDiaries([])
    if (authUser) {
      const restored = takeDiaryComposeDraftForUser(authUser.id)
      if (restored) {
        setContent(restored)
        setResultVisible(false)
        setEmotion(null)
        setError(null)
        contentRevisionRef.current += 1
      }
      void loadDiariesForUser(authUser.id)
    }
  }, [authUser, loadDiariesForUser])

  const discardDiaryCompose = useCallback(() => {
    setContent('')
    setResultVisible(false)
    setEmotion(null)
    setError(null)
    setLoading(false)
    setSaving(false)
    contentRevisionRef.current += 1
  }, [])

  const diaryComposeDirty = isDiaryComposeDirty(content)
  useUnsavedComposeGuard('diary-compose', diaryComposeDirty, discardDiaryCompose)

  const trimmed = content.trim()
  const busy = loading || saving
  const withinMaxLength = trimmed.length <= DIARY_CONTENT_MAX_CHARS
  const canAnalyze = trimmed.length > 0 && withinMaxLength && !busy
  const canSave = trimmed.length > 0 && withinMaxLength && !busy && authUser !== null

  function handleContentChange(event: ChangeEvent<HTMLTextAreaElement>) {
    setContent(event.target.value)
    setResultVisible(false)
    setEmotion(null)
    setError(null)
    setLoading(false)
    contentRevisionRef.current += 1
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (authUser !== null) {
      return
    }
    if (!trimmed || busy) return

    const revisionAtSubmit = contentRevisionRef.current
    const userIdAtSubmit = authUserIdRef.current
    setLoading(true)
    setError(null)
    setResultVisible(false)
    setEmotion(null)

    const requestBody: AnalyzeEmotionRequest = { content: trimmed }

    try {
      const response = await fetch('/api/emotions/analyze', {
        method: 'POST',
        credentials: 'include',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(requestBody),
      })

      if (
        shouldDropStaleAnalyzeResult(
          revisionAtSubmit,
          contentRevisionRef.current,
          userIdAtSubmit,
          authUserIdRef.current,
        )
      ) {
        return
      }

      if (!response.ok) {
        const apiMessage = await readApiErrorMessage(response)
        const retryAfter = response.headers.get('Retry-After')
        setError(messageForAnalyzeHttpError(response.status, apiMessage, retryAfter))
        return
      }

      const data: unknown = await response.json()

      if (
        shouldDropStaleAnalyzeResult(
          revisionAtSubmit,
          contentRevisionRef.current,
          userIdAtSubmit,
          authUserIdRef.current,
        )
      ) {
        return
      }

      const parsedEmotion = parseEmotionFromResponse(data)
      if (parsedEmotion === null) {
        setError('감정 분석에 실패했습니다. 다시 시도해 주세요.')
        return
      }

      setEmotion(parsedEmotion)
      setEmotionPlayToken((n) => n + 1)
      setResultVisible(true)
    } catch {
      if (revisionAtSubmit === contentRevisionRef.current) {
        setError('서버에 연결할 수 없습니다. 다시 시도해 주세요.')
      }
    } finally {
      setLoading(false)
    }
  }

  async function handleSave() {
    if (!trimmed || busy || !authUser) return

    const revisionAtSave = contentRevisionRef.current
    const ownerAtSave = listOwnerRef.current
    if (ownerAtSave === null) {
      return
    }

    setSaving(true)
    setError(null)

    try {
      const result = await createDiary(trimmed)

      if (revisionAtSave !== contentRevisionRef.current) {
        return
      }
      if (listOwnerRef.current !== ownerAtSave) {
        return
      }

      if (!result.ok) {
        if (await handleProtectedApiFailure(result.status, result.message ?? null)) {
          onProtectedAuthLost()
          return
        }
        setError(result.message ?? '일기 저장에 실패했습니다.')
        return
      }

      setDiaries((prev) => {
        if (prev.some((entry) => entry.id === result.data.id)) {
          return prev
        }
        return [result.data, ...prev]
      })
      setCalendarRefresh((n) => n + 1)
      setEmotion(result.data.emotion)
      setEmotionPlayToken((n) => n + 1)
      setResultVisible(true)
      setContent('')
      contentRevisionRef.current += 1
    } finally {
      setSaving(false)
    }
  }

  const calendarBlock =
    authUser !== null ? (
      <DiaryEmotionCalendar
        key={`cal-${authUser.id}`}
        userId={authUser.id}
        listOwnerRef={listOwnerRef}
        onProtectedAuthLost={onProtectedAuthLost}
        refreshToken={calendarRefresh}
      />
    ) : null

  return (
    <main className="app-main-inner page-mypage">
      {authUser && (
        <MypageProfileHero
          authUser={authUser}
          onAuthUserChange={onAuthUserChange}
          onProtectedAuthLost={onProtectedAuthLost}
          onPasswordChangeSuccess={onPasswordChangeSuccess}
          onWithdrawSuccess={onWithdrawSuccess}
          todayEmotionRefreshToken={calendarRefresh}
        />
      )}

      <div className="mypage-layout mypage-layout--split">
        <section className="mypage-layout__primary">
          <section className="mypage-compose" aria-labelledby="mypage-compose-title">
            <header className="mypage-compose__intro">
              <h1 id="mypage-compose-title" className="mypage-compose__title">
                일기 쓰기
              </h1>
              <p className="mypage-compose__lead">
                오늘 있었던 일을 적으면 저장 후 대표 감정을 바로 확인할 수 있어요.
              </p>
            </header>
            <form className="mypage-compose__form" onSubmit={handleSubmit}>
              <label className="field-label mypage-compose__label" htmlFor="diary-content">
                일기 내용
              </label>
              <textarea
                id="diary-content"
                className="field mypage-compose__field"
                value={content}
                onChange={handleContentChange}
                disabled={busy}
                rows={8}
                maxLength={DIARY_CONTENT_MAX_CHARS}
                placeholder="오늘 있었던 일을 편하게 적어 보세요."
                aria-describedby="diary-content-limit"
              />
              <p id="diary-content-limit" className="status-muted composer-hint mypage-compose__hint">
                본문은 최대 {DIARY_CONTENT_MAX_CHARS}자까지 입력할 수 있습니다.
              </p>
              {error && (
                <p className="alert alert--error mypage-compose__error" role="alert">
                  {error}
                </p>
              )}
              <div className="mypage-compose__actions">
                {authUser ? (
                  <button
                    type="button"
                    className="btn btn-primary btn--emphasis mypage-compose__submit"
                    onClick={() => void handleSave()}
                    disabled={!canSave}
                  >
                    {saving ? '저장 중…' : '분석하고 저장'}
                  </button>
                ) : (
                  <button
                    type="submit"
                    className="btn btn-primary btn--emphasis mypage-compose__submit"
                    disabled={!canAnalyze}
                  >
                    {loading ? '분석 중…' : '대표 감정 확인'}
                  </button>
                )}
              </div>
              {resultVisible && emotion && (
                <div className="mypage-compose__result">
                  <EmotionAnimatedResultCard emotionStored={emotion} playToken={emotionPlayToken} />
                </div>
              )}
            </form>
          </section>
        </section>

        {authUser && <aside className="mypage-layout__aside">{calendarBlock}</aside>}

        <div className="mypage-layout__rest">
          {authUser && (
            <CommunityReplyNotificationsSection
              key={`notifications-${authUser.id}`}
              userId={authUser.id}
              listOwnerRef={listOwnerRef}
              onProtectedAuthLost={onProtectedAuthLost}
            />
          )}
          {authUser && (
            <MyCommunityActivitySection
              key={`community-${authUser.id}`}
              userId={authUser.id}
              listOwnerRef={listOwnerRef}
              onProtectedAuthLost={onProtectedAuthLost}
            />
          )}
          {authUser && !listLoading && !listLoadError && diaries.length > 0 && (
            <DiaryEmotionStats diaries={diaries} />
          )}
          {authUser && listLoadError && (
            <ReadFetchErrorPanel
              message={listLoadError}
              retrying={listRetrying || listLoading}
              onRetry={() => {
                if (!authUser) {
                  return
                }
                setListRetrying(true)
                void loadDiariesForUser(authUser.id)
              }}
            />
          )}
          {authUser && !listLoadError && (
            <DiaryListSection
              key={authUser.id}
              diaries={diaries}
              listLoading={listLoading}
              listHasMore={listHasMore}
              listLoadMoreLoading={listLoadMoreLoading}
              onLoadMore={() => void loadMoreDiaries()}
              listOwnerRef={listOwnerRef}
              onDiaryUpdated={(entry) => {
                setDiaries((prev) => prev.map((item) => (item.id === entry.id ? entry : item)))
                setCalendarRefresh((n) => n + 1)
              }}
              onDiaryRemoved={(id) => {
                setDiaries((prev) => prev.filter((item) => item.id !== id))
                setCalendarRefresh((n) => n + 1)
              }}
              onProtectedAuthLost={onProtectedAuthLost}
              onShowToast={onShowToast}
            />
          )}
        </div>
      </div>
    </main>
  )
}