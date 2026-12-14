import { useEffect, useState } from 'react'

type AuthorCommunityAvatarProps = {
  avatarUrl?: string | null
  className?: string
}

export default function AuthorCommunityAvatar({ avatarUrl, className }: AuthorCommunityAvatarProps) {
  const [failed, setFailed] = useState(false)

  useEffect(() => {
    setFailed(false)
  }, [avatarUrl])

  const classes = ['author-community-meta__avatar', className].filter(Boolean).join(' ')

  if (!avatarUrl || failed) {
    return (
      <span className={`${classes} author-community-meta__avatar--placeholder`} aria-hidden>
        <svg viewBox="0 0 24 24" focusable="false">
          <circle cx="12" cy="8" r="4" fill="currentColor" opacity="0.35" />
          <path d="M4 20c1.5-4 6-5 8-5s6.5 1 8 5" fill="currentColor" opacity="0.35" />
        </svg>
      </span>
    )
  }

  return (
    <img
      className={classes}
      src={avatarUrl}
      alt=""
      decoding="async"
      referrerPolicy="no-referrer"
      onError={() => setFailed(true)}
    />
  )
}