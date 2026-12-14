import type { ReactNode } from 'react'
import { AuthorTodayEmotionLine } from './authorTodayEmotionDisplay.tsx'

type AuthorCommunityMetaProps = {
  displayName: string
  authorTodayEmotion?: string | null
  avatarUrl?: string | null
  size?: 'sm' | 'md'
  trailing?: ReactNode
  emotionStyle?: 'full' | 'compact'
}

export default function AuthorCommunityMeta({
  displayName,
  authorTodayEmotion,
  size = 'sm',
  trailing,
  emotionStyle = 'full',
}: AuthorCommunityMetaProps) {
  return (
    <span className={`author-community-meta author-community-meta--${size}`}>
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