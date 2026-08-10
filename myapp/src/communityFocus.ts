export type CommunityFocusTarget = {
  postId: number
  commentId?: number
}

export function parseCommunityFocusSearchParams(
  searchParams: URLSearchParams,
): CommunityFocusTarget | null {
  const postId = Number(searchParams.get('post'))
  const commentId = Number(searchParams.get('comment'))
  if (!Number.isFinite(postId) || postId <= 0) {
    return null
  }
  const parsed: CommunityFocusTarget = { postId }
  if (Number.isFinite(commentId) && commentId > 0) {
    parsed.commentId = commentId
  }
  return parsed
}

export function communityFocusPath(postId: number, commentId?: number): string {
  const params = new URLSearchParams({ post: String(postId) })
  if (commentId !== undefined && commentId > 0) {
    params.set('comment', String(commentId))
  }
  return `/community?${params.toString()}`
}