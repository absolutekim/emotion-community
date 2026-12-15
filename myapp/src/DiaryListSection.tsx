import { useCallback, useMemo, useState, type ChangeEvent, type MutableRefObject } from 'react'
import { isTextDirty } from './unsavedComposeDirty.ts'
import { useRequestLeave, useUnsavedComposeGuard } from './useUnsavedComposeGuard.ts'
import { deleteDiary, updateDiary, type DiaryResponse } from './api/diaries.ts'
import { handleProtectedApiFailure } from './authProtectedApi.ts'
import { DIARY_CONTENT_MAX_CHARS } from './diaryContentLimits.ts'
import EmotionStaticDisplay from './EmotionStaticDisplay.tsx'
import { DIARY_DELETED_TOAST_MESSAGE, DIARY_UPDATED_TOAST_MESSAGE } from './appToastMessages.ts'

type DiaryListSectionProps = {
  diaries: DiaryResponse[]
  listLoading: boolean
  listHasMore: boolean
  listLoadMoreLoading: boolean
  onLoadMore: () => void
  listOwnerRef: MutableRefObject<number | null>
  onDiaryUpdated: (entry: DiaryResponse) => void
  onDiaryRemoved: (id: number) => void
  onProtectedAuthLost: () => void
  onShowToast?: (message: string) => void
}

function formatCreatedAt(iso: string): string {
  const date = new Date(iso)
  if (Number.isNaN(date.getTime())) {
    return iso
  }
  return date.toLocaleString('ko-KR')
}

export default function DiaryListSection({
  diaries,
  listLoading,
  listHasMore,
  listLoadMoreLoading,
  onLoadMore,
  listOwnerRef,
  onDiaryUpdated,
  onDiaryRemoved,
  onProtectedAuthLost,
  onShowToast,
}: DiaryListSectionProps) {
  const [editingId, setEditingId] = useState<number | null>(null)
  const [editContent, setEditContent] = useState('')
  const [editError, setEditError] = useState<string | null>(null)
  const [editSaving, setEditSaving] = useState(false)
  const [deletingId, setDeletingId] = useState<number | null>(null)
  const requestLeave = useRequestLeave()

  function cancelEdit() {
    setEditingId(null)
    setEditContent('')
    setEditError(null)
    setEditSaving(false)
  }

  function startEdit(entry: DiaryResponse) {
    setEditingId(entry.id)
    setEditContent(entry.content)
    setEditError(null)
  }

  const editingEntry = useMemo(
    () => (editingId !== null ? diaries.find((entry) => entry.id === editingId) : null),
    [diaries, editingId],
  )
  const diaryEditDirty =
    editingEntry !== null && editingEntry !== undefined && isTextDirty(editContent, editingEntry.content)

  const discardDiaryEdit = useCallback(() => {
    cancelEdit()
  }, [])

  useUnsavedComposeGuard('diary-list-edit', Boolean(diaryEditDirty), discardDiaryEdit)

  function handleCancelEditClick() {
    requestLeave(cancelEdit, cancelEdit)
  }

  async function handleEditSave(entryId: number) {
    if (editSaving) return
    const trimmed = editContent.trim()
    if (!trimmed) {
      setEditError('일기 내용을 입력해 주세요.')
      return
    }
    if (trimmed.length > DIARY_CONTENT_MAX_CHARS) {
      setEditError(`일기 본문은 최대 ${DIARY_CONTENT_MAX_CHARS}자까지 입력할 수 있습니다.`)
      return
    }

    const ownerAtStart = listOwnerRef.current
    if (ownerAtStart === null) {
      onProtectedAuthLost()
      return
    }

    setEditSaving(true)
    setEditError(null)

    const result = await updateDiary(entryId, trimmed)
    setEditSaving(false)

    if (listOwnerRef.current !== ownerAtStart) {
      return
    }

    if (!result.ok) {
      if (await handleProtectedApiFailure(result.status, result.message ?? null)) {
        onProtectedAuthLost()
        return
      }
      setEditError(result.message ?? '일기 수정에 실패했습니다.')
      return
    }

    onDiaryUpdated(result.data)
    onShowToast?.(DIARY_UPDATED_TOAST_MESSAGE)
    cancelEdit()
  }

  async function handleDelete(entryId: number) {
    if (deletingId !== null) return
    if (!window.confirm('이 일기를 삭제할까요?')) {
      return
    }

    const ownerAtStart = listOwnerRef.current
    if (ownerAtStart === null) {
      onProtectedAuthLost()
      return
    }

    setDeletingId(entryId)
    setEditError(null)

    const result = await deleteDiary(entryId)
    setDeletingId(null)

    if (listOwnerRef.current !== ownerAtStart) {
      return
    }

    if (!result.ok) {
      if (await handleProtectedApiFailure(result.status, result.message ?? null)) {
        onProtectedAuthLost()
        return
      }
      setEditError(result.message ?? '일기 삭제에 실패했습니다.')
      return
    }

    if (editingId === entryId) {
      cancelEdit()
    }
    onDiaryRemoved(entryId)
    onShowToast?.(DIARY_DELETED_TOAST_MESSAGE)
  }

  return (
    <section className="card">
      <h2 className="section-title">저장한 일기</h2>
      {editError && editingId === null && (
        <p className="alert alert--error" role="alert">
          {editError}
        </p>
      )}
      {listLoading && <p className="status-muted">목록을 불러오는 중…</p>}
      {!listLoading && diaries.length === 0 && (
        <p className="empty-state">저장된 일기가 없습니다.</p>
      )}
      <ul className="diary-list">
        {diaries.map((entry) => {
          const editingThis = editingId === entry.id
          const editTrimmed = editingThis ? editContent.trim() : ''
          const editOverLimit = editingThis && editTrimmed.length > DIARY_CONTENT_MAX_CHARS

          return (
          <li key={entry.id} className="diary-item">
            <div className="item-meta">
              {editingId === entry.id ? (
                <span className="emotion-badge">편집 중</span>
              ) : (
                <span className="emotion-badge">
                  <EmotionStaticDisplay emotionStored={entry.emotion} />
                </span>
              )}
              <time className="item-date" dateTime={entry.createdAt}>
                {formatCreatedAt(entry.createdAt)}
              </time>
            </div>

            {editingId === entry.id ? (
              <>
                <textarea
                  id={`edit-${entry.id}`}
                  className="field"
                  aria-label="일기 본문 수정"
                  value={editContent}
                  onChange={(event: ChangeEvent<HTMLTextAreaElement>) => {
                    setEditContent(event.target.value)
                    setEditError(null)
                  }}
                  rows={6}
                  maxLength={editOverLimit ? undefined : DIARY_CONTENT_MAX_CHARS}
                  aria-describedby={editOverLimit ? `edit-limit-${entry.id}` : undefined}
                  disabled={editSaving}
                />
                {editOverLimit && (
                  <p id={`edit-limit-${entry.id}`} className="alert alert--error" role="alert">
                    본문이 {DIARY_CONTENT_MAX_CHARS}자를 넘습니다. 저장하려면 {DIARY_CONTENT_MAX_CHARS}자 이하로 줄여 주세요.
                  </p>
                )}
                {editError && (
                  <p className="alert alert--error" role="alert">
                    {editError}
                  </p>
                )}
                <div className="btn-row btn-row--start">
                  <button
                    type="button"
                    className="btn btn-primary"
                    onClick={() => void handleEditSave(entry.id)}
                    disabled={editSaving || editTrimmed.length === 0 || editOverLimit}
                  >
                    {editSaving ? '저장 중…' : '저장'}
                  </button>
                  <button
                    type="button"
                    className="btn btn-secondary"
                    onClick={handleCancelEditClick}
                    disabled={editSaving}
                  >
                    취소
                  </button>
                </div>
              </>
            ) : (
              <>
                <p className="item-body diary-item__body">{entry.content}</p>
                <div className="btn-row btn-row--start diary-item__actions">
                  <button
                    type="button"
                    className="btn btn-secondary"
                    onClick={() => startEdit(entry)}
                    disabled={deletingId !== null || editingId !== null}
                  >
                    수정
                  </button>
                  <button
                    type="button"
                    className="btn btn-ghost"
                    onClick={() => void handleDelete(entry.id)}
                    disabled={deletingId === entry.id || editingId !== null}
                  >
                    {deletingId === entry.id ? '삭제 중…' : '삭제'}
                  </button>
                </div>
              </>
            )}
          </li>
        )})}
      </ul>
      {listHasMore && (
        <div className="btn-row btn-row--start diary-list__more">
          <button
            type="button"
            className="btn btn-secondary"
            onClick={onLoadMore}
            disabled={listLoadMoreLoading || listLoading}
          >
            {listLoadMoreLoading ? '불러오는 중…' : '더보기'}
          </button>
        </div>
      )}
    </section>
  )
}