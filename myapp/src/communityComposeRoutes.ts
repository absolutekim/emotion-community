export function communityComposePath(returnPage: number): string {
  const page = Number.isFinite(returnPage) && returnPage > 1 ? returnPage : 1
  return page > 1
    ? `/community/posts/new?returnPage=${page}`
    : '/community/posts/new'
}

export function communityListPath(returnPage: number): string {
  const page = Number.isFinite(returnPage) && returnPage > 1 ? returnPage : 1
  return page > 1 ? `/community?page=${page}` : '/community'
}

export function parseReturnPageParam(searchParams: URLSearchParams): number {
  const raw = searchParams.get('returnPage')
  if (!raw) return 1
  const n = Number.parseInt(raw, 10)
  return Number.isFinite(n) && n >= 1 ? n : 1
}