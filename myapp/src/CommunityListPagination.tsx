import { buildCommunityPageTokens } from './communityListPagination.ts'

type CommunityListPaginationProps = {
  page: number
  totalPages: number
  disabled?: boolean
  onGoToPage: (page: number) => void
}

export default function CommunityListPagination({
  page,
  totalPages,
  disabled = false,
  onGoToPage,
}: CommunityListPaginationProps) {
  if (totalPages <= 1) {
    return null
  }

  const tokens = buildCommunityPageTokens(page, totalPages)

  return (
    <nav className="community-pagination" aria-label="공개 글 페이지">
      <div className="community-pagination__inner">
        <button
          type="button"
          className="community-pagination__nav"
          disabled={disabled || page <= 1}
          onClick={() => onGoToPage(page - 1)}
        >
          이전
        </button>
        <ul className="community-pagination__pages">
          {tokens.map((token, index) =>
            token === 'ellipsis' ? (
              <li key={`ellipsis-${index}`} className="community-pagination__ellipsis" aria-hidden>
                …
              </li>
            ) : (
              <li key={token}>
                <button
                  type="button"
                  className={
                    token === page
                      ? 'community-pagination__page community-pagination__page--current'
                      : 'community-pagination__page'
                  }
                  aria-current={token === page ? 'page' : undefined}
                  disabled={disabled || token === page}
                  onClick={() => onGoToPage(token)}
                >
                  {token}
                </button>
              </li>
            ),
          )}
        </ul>
        <button
          type="button"
          className="community-pagination__nav"
          disabled={disabled || page >= totalPages}
          onClick={() => onGoToPage(page + 1)}
        >
          다음
        </button>
      </div>
    </nav>
  )
}