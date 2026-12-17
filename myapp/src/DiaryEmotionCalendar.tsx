import { useCallback, useEffect, useMemo, useState, type MutableRefObject } from 'react'
import { fetchDiaryCalendarMonth, type DiaryResponse } from './api/diaries.ts'
import { handleProtectedApiFailure } from './authProtectedApi.ts'
import { diaryDisplayTimeZone, diaryLocalDateKey } from './diaryDate.ts'
import EmotionStaticDisplay from './EmotionStaticDisplay.tsx'
import { formatEmotionLabel } from './emotionCatalog.ts'

type DiaryEmotionCalendarProps = {
  userId: number
  listOwnerRef: MutableRefObject<number | null>
  onProtectedAuthLost: () => void
  refreshToken: number
}

const WEEKDAY_LABELS = ['일', '월', '화', '수', '목', '금', '토'] as const

function monthLabel(year: number, month: number): string {
  return `${year}년 ${month}월`
}

function buildCalendarCells(year: number, month: number): (number | null)[] {
  const firstWeekday = new Date(year, month - 1, 1).getDay()
  const daysInMonth = new Date(year, month, 0).getDate()
  const cells: (number | null)[] = []
  for (let i = 0; i < firstWeekday; i++) {
    cells.push(null)
  }
  for (let day = 1; day <= daysInMonth; day++) {
    cells.push(day)
  }
  while (cells.length % 7 !== 0) {
    cells.push(null)
  }
  return cells
}

function todayYearMonth(): { year: number; month: number } {
  const now = new Date()
  return { year: now.getFullYear(), month: now.getMonth() + 1 }
}

export default function DiaryEmotionCalendar({
  userId,
  listOwnerRef,
  onProtectedAuthLost,
  refreshToken,
}: DiaryEmotionCalendarProps) {
  const initial = todayYearMonth()
  const [year, setYear] = useState(initial.year)
  const [month, setMonth] = useState(initial.month)
  const [diaries, setDiaries] = useState<DiaryResponse[]>([])
  const [loading, setLoading] = useState(false)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [selectedDateKey, setSelectedDateKey] = useState<string | null>(null)

  const timeZone = diaryDisplayTimeZone()

  const loadMonth = useCallback(async (y: number, m: number, ownerId: number) => {
    listOwnerRef.current = ownerId
    setLoading(true)
    setLoadError(null)
    setSelectedDateKey(null)

    const result = await fetchDiaryCalendarMonth(y, m)
    setLoading(false)

    if (listOwnerRef.current !== ownerId) {
      return
    }
    if (!result.ok) {
      if (await handleProtectedApiFailure(result.status, null)) {
        onProtectedAuthLost()
      }
      return
    }
    if (!result.ok) {
      setDiaries([])
      setLoadError('달력을 불러오지 못했습니다.')
      return
    }
    setDiaries(result.data)
  }, [listOwnerRef, onProtectedAuthLost])

  useEffect(() => {
    void loadMonth(year, month, userId)
  }, [year, month, userId, refreshToken, loadMonth])

  const byDate = useMemo(() => {
    const map = new Map<string, DiaryResponse[]>()
    for (const entry of diaries) {
      const key = diaryLocalDateKey(entry.createdAt, timeZone)
      const bucket = map.get(key)
      if (bucket) {
        bucket.push(entry)
      } else {
        map.set(key, [entry])
      }
    }
    return map
  }, [diaries, timeZone])

  const cells = useMemo(() => buildCalendarCells(year, month), [year, month])

  function goPrevMonth() {
    if (month === 1) {
      setYear((y) => y - 1)
      setMonth(12)
    } else {
      setMonth((m) => m - 1)
    }
  }

  function goNextMonth() {
    if (month === 12) {
      setYear((y) => y + 1)
      setMonth(1)
    } else {
      setMonth((m) => m + 1)
    }
  }

  const selectedEntries = selectedDateKey ? (byDate.get(selectedDateKey) ?? []) : []

  return (
    <section className="emotion-calendar emotion-calendar--mypage" aria-labelledby="emotion-calendar-title">
      <EmotionCalendarHeader
        id="emotion-calendar-title"
        year={year}
        month={month}
        onPrev={goPrevMonth}
        onNext={goNextMonth}
        loading={loading}
      />
      {loadError && (
        <p className="alert alert--error" role="alert">
          {loadError}
        </p>
      )}
      <div className="emotion-calendar__weekdays" aria-hidden="true">
        {WEEKDAY_LABELS.map((label) => (
          <span key={label} className="emotion-calendar__weekday">
            {label}
          </span>
        ))}
      </div>
      <EmotionCalendarGrid
        cells={cells}
        year={year}
        month={month}
        timeZone={timeZone}
        byDate={byDate}
        selectedDateKey={selectedDateKey}
        onSelect={setSelectedDateKey}
      />
      {loading && diaries.length === 0 && (
        <p className="status-muted emotion-calendar__status">불러오는 중…</p>
      )}
      {!loading && diaries.length === 0 && !loadError && (
        <p className="status-muted emotion-calendar__status">이 달에 저장된 일기가 없습니다.</p>
      )}
      {selectedDateKey && (
        <DayDetailPanel
          dateKey={selectedDateKey}
          entries={selectedEntries}
          onClose={() => setSelectedDateKey(null)}
        />
      )}
    </section>
  )
}

function EmotionCalendarHeader(props: {
  id: string
  year: number
  month: number
  onPrev: () => void
  onNext: () => void
  loading: boolean
}) {
  return (
    <div className="emotion-calendar__header">
      <h2 id={props.id} className="emotion-calendar__title">
        감정 달력
      </h2>
      <div className="emotion-calendar__nav">
        <button
          type="button"
          className="btn btn-secondary btn--compact"
          onClick={props.onPrev}
          disabled={props.loading}
          aria-label="이전 달"
        >
          이전 달
        </button>
        <span className="emotion-calendar__month" aria-live="polite">
          {monthLabel(props.year, props.month)}
        </span>
        <button
          type="button"
          className="btn btn-secondary btn--compact"
          onClick={props.onNext}
          disabled={props.loading}
          aria-label="다음 달"
        >
          다음 달
        </button>
      </div>
    </div>
  )
}

function EmotionCalendarGrid(props: {
  cells: (number | null)[]
  year: number
  month: number
  timeZone: string
  byDate: Map<string, DiaryResponse[]>
  selectedDateKey: string | null
  onSelect: (key: string) => void
}) {
  return (
    <div className="emotion-calendar__grid" role="grid" aria-label={`${props.year}년 ${props.month}월`}>
      {props.cells.map((day, index) => {
        if (day === null) {
          return <EmotionCalendarEmptyCell key={`empty-${index}`} />
        }
        const key = `${props.year}-${String(props.month).padStart(2, '0')}-${String(day).padStart(2, '0')}`
        const entries = props.byDate.get(key) ?? []
        const emotions = [...new Set(entries.map((e) => e.emotion))]
        const primaryEmotion = emotions[0] ?? undefined
        const selected = props.selectedDateKey === key
        return (
          <button
            key={key}
            type="button"
            role="gridcell"
            className={
              entries.length > 0
                ? selected
                  ? 'emotion-calendar__day emotion-calendar__day--has-data emotion-calendar__day--selected'
                  : 'emotion-calendar__day emotion-calendar__day--has-data'
                : selected
                  ? 'emotion-calendar__day emotion-calendar__day--selected'
                  : 'emotion-calendar__day'
            }
            data-emotion={primaryEmotion}
            aria-pressed={selected}
            aria-label={
              entries.length > 0
                ? `${props.month}월 ${day}일, 일기 ${entries.length}건, ${emotions.map(formatEmotionLabel).join(', ')}`
                : `${props.month}월 ${day}일, 일기 없음`
            }
            onClick={() => props.onSelect(key)}
          >
            <span className="emotion-calendar__day-num">{day}</span>
            {entries.length > 0 && (
              <span className="emotion-calendar__day-meta">
                <span className="emotion-calendar__day-count">{entries.length}건</span>
                <span className="emotion-calendar__day-emotions">
                  {emotions.map((e) => (
                    <span key={e} className="emotion-calendar__day-emotion-chip">
                      {formatEmotionLabel(e)}
                    </span>
                  ))}
                </span>
              </span>
            )}
          </button>
        )
      })}
    </div>
  )
}

function EmotionCalendarEmptyCell() {
  return <span className="emotion-calendar__day emotion-calendar__day--empty" aria-hidden="true" />
}

function DayDetailPanel(props: {
  dateKey: string
  entries: DiaryResponse[]
  onClose: () => void
}) {
  const [, month, day] = props.dateKey.split('-').map((p) => Number.parseInt(p, 10))
  return (
    <div className="emotion-calendar__detail" role="region" aria-label={`${month}월 ${day}일 일기`}>
      <div className="emotion-calendar__detail-header">
        <h3 className="emotion-calendar__detail-title">
          {month}월 {day}일 ({props.entries.length}건)
        </h3>
        <button type="button" className="btn btn-ghost btn--compact" onClick={props.onClose}>
          닫기
        </button>
      </div>
      {props.entries.length === 0 ? (
        <p className="status-muted">이 날짜에 저장된 일기가 없습니다.</p>
      ) : (
        <ul className="emotion-calendar__detail-list">
          {props.entries.map((entry) => (
            <li key={entry.id} className="emotion-calendar__detail-item">
              <p className="emotion-calendar__detail-emotion">
                대표 감정:{' '}
                <strong>
                  <EmotionStaticDisplay emotionStored={entry.emotion} />
                </strong>
              </p>
              <p className="emotion-calendar__detail-body">{entry.content}</p>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}