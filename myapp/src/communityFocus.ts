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

export function parseCommunityCommentFocus(searchParams: URLSearchParams): number | undefined {
  const commentId = Number(searchParams.get('comment'))
  if (Number.isFinite(commentId) && commentId > 0) {
    return commentId
  }
  return undefined
}

export function parseCommunityReturnPage(searchParams: URLSearchParams): number {
  const page = Number(searchParams.get('returnPage'))
  if (Number.isFinite(page) && page >= 1) {
    return Math.floor(page)
  }
  return 1
}

export function communityFocusPath(postId: number, commentId?: number): string {
  const base = `/community/posts/${postId}`
  if (commentId !== undefined && commentId > 0) {
    return `${base}?comment=${commentId}`
  }
  return base
}