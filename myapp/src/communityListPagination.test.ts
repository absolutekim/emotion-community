import { describe, expect, it } from 'vitest'
import { buildCommunityPageTokens } from './communityListPagination.ts'

describe('buildCommunityPageTokens', () => {
  it('shows neighbors and ellipses for many pages', () => {
    expect(buildCommunityPageTokens(5, 10)).toEqual([1, 'ellipsis', 4, 5, 6, 'ellipsis', 10])
  })

  it('returns a single page token', () => {
    expect(buildCommunityPageTokens(1, 1)).toEqual([1])
  })
})