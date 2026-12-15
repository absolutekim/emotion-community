import { useCallback, useEffect, useState, type MutableRefObject } from 'react'
import { useGuardedNavigate } from './useGuardedNavigate.ts'
import {
  fetchCommunityReplyNotifications,
  markCommunityReplyNotificationRead,
  type CommunityReplyNotificationItem,
} from './api/community.ts'
import { handleProtectedApiFailure } from './authProtectedApi.ts'
import { communityFocusPath } from './communityFocus.ts'

type CommunityReplyNotificationsSectionProps = {
  userId: number
  listOwnerRef: MutableRefObject<number | null>
  onProtectedAuthLost: () => void
}

function formatCreatedAt(iso: string): string {
  const date = new Date(iso)
  if (Number.isNaN(date.getTime())) {
    return iso
  }
  return date.toLocaleString('ko-KR')
}

export default function CommunityReplyNotificationsSection({
  userId,
  listOwnerRef,
  onProtectedAuthLost,
}: CommunityReplyNotificationsSectionProps) {
  const navigate = useGuardedNavigate()
  const [items, setItems] = useState<CommunityReplyNotificationItem[]>([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [openingId, setOpeningId] = useState<number | null>(null)

  const load = useCallback(async (ownerId: number) => {
    listOwnerRef.current = ownerId
    setLoading(true)
    setError(null)

    const result = await fetchCommunityReplyNotifications()
    setLoading(false)

    if (listOwnerRef.current !== ownerId) {
      return
    }
    if (!result.ok) {
      if (await handleProtectedApiFailure(result.status, null)) {
        onProtectedAuthLost()
        return
      }
    }
    if (!result.ok) {
      setItems([])
      setError('답글 알림을 불러오지 못했습니다.')
      return
    }
    setItems(result.data)
  }, [listOwnerRef, onProtectedAuthLost])

  useEffect(() => {
    void load(userId)
  }, [userId, load])

  async function handleOpen(item: CommunityReplyNotificationItem) {
    if (!item.navigable || item.postId == null || item.replyCommentId == null || openingId !== null) {
      return
    }
    setOpeningId(item.id)
    const result = await markCommunityReplyNotificationRead(item.id)
    setOpeningId(null)
    if (listOwnerRef.current !== userId) {
      return
    }
    if (!result.ok) {
      if (await handleProtectedApiFailure(result.status, null)) {
        onProtectedAuthLost()
        return
      }
    }
    if (!result.ok) {
      setError('알림을 처리하지 못했습니다.')
      return
    }
    setItems((prev) => prev.map((row) => (row.id === item.id ? result.data : row)))
    navigate(communityFocusPath(item.postId, item.replyCommentId))
  }

  const unreadCount = items.filter((item) => !item.read).length

  return (
    <section className="card my-notifications" aria-labelledby="my-notifications-title">
      <h2 id="my-notifications-title" className="section-title">
        답글 알림
        {unreadCount > 0 && (
          <span className="my-notifications__badge" aria-label={`읽지 않음 ${unreadCount}건`}>
            {unreadCount}
          </span>
        )}
      </h2>
      {error && (
        <p className="alert alert--error" role="alert">
          {error}
        </p>
      )}
      {loading && items.length === 0 && <p className="status-muted">불러오는 중…</p>}
      {!loading && items.length === 0 ? (
        <p className="status-muted">받은 답글 알림이 없습니다.</p>
      ) : (
        <ul className="my-notifications__list">
          {items.map((item) => {
            const summary = (
              <>
                <span className="my-notifications__primary">
                  <strong>{item.actorDisplayName}</strong>
                  님이 「{item.postTitle}」글에 답글을 남겼습니다.
                </span>
                <span className="my-notifications__meta">{formatCreatedAt(item.createdAt)}</span>
              </>
            )
            return (
              <li
                key={item.id}
                className={`my-notifications__item${item.read ? '' : ' my-notifications__item--unread'}`}
              >
                {item.navigable ? (
                  <button
                    type="button"
                    className="my-notifications__button"
                    onClick={() => void handleOpen(item)}
                    disabled={openingId === item.id}
                  >
                    {summary}
                  </button>
                ) : (
                  <div className="my-notifications__static" aria-disabled="true">
                    {summary}
                    <span className="my-notifications__unavailable">이동할 수 없는 알림입니다.</span>
                  </div>
                )}
              </li>
            )
          })}
        </ul>
      )}
    </section>
  )
}