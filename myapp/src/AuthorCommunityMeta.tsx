import type { ReactNode } from 'react'
import { AuthorTodayEmotionLine } from './authorTodayEmotionDisplay.tsx'
import AuthorCommunityAvatar from './AuthorCommunityAvatar.tsx'

type AuthorCommunityMetaProps = {
  displayName: string
  authorTodayEmotion?: string | null
  avatarUrl?: string | null
  size?: 'sm' | 'md'
  trailing?: ReactNode
  /** 목록 등 좁은 영역 — 감정 라벨 문구 생략 */
  emotionStyle?: 'full' | 'compact'
}

export default function AuthorCommunityMeta({
  displayName,
  authorTodayEmotion,
  avatarUrl,
  size = 'sm',
  trailing,
  emotionStyle = 'full',
}: AuthorCommunityMetaProps) {
  return (
    <span className={`author-community-meta author-community-meta--${size}`}>
      <AuthorCommunityAvatar avatarUrl={avatarUrl} />
      <span className="author-community-meta__text">
        <span className="author-community-meta__name" title={displayName}>
          {displayName}
        </span>
        <AuthorTodayEmotionLine authorTodayEmotion={authorTodayEmotion} variant={emotionStyle} />
        {trailing}
      </span>
    </span>
  )
}