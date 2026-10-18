export const COMMUNITY_PAGE_SIZE = 20

export type CommunityPageToken = number | 'ellipsis'

export function parseCommunityPageParam(searchParams: URLSearchParams): number {
  const raw = searchParams.get('page')
  if (!raw) {
    return 1
  }
  const n = Number(raw)
  if (!Number.isFinite(n) || n < 1) {
    return 1
  }
  return Math.floor(n)
}

/** Builds 1 … (current-1) current (current+1) … last style tokens. */
export function buildCommunityPageTokens(current: number, total: number): CommunityPageToken[] {
  if (total <= 0) {
    return []
  }
  if (total === 1) {
    return [1]
  }
  const show = new Set<number>()
  for (let p = 1; p <= total; p += 1) {
    if (p === 1 || p === total || Math.abs(p - current) <= 1) {
      show.add(p)
    }
  }
  const tokens: CommunityPageToken[] = []
  let previous = 0
  const ordered = [...show].sort((a, b) => a - b)
  for (const p of ordered) {
    if (previous > 0 && p - previous > 1) {
      tokens.push('ellipsis')
    }
    tokens.push(p)
    previous = p
  }
  return tokens
}