import GuardedLink from './GuardedLink.tsx'

type CommunityPostNotFoundPanelProps = {
  listHref: string
}

export default function CommunityPostNotFoundPanel({ listHref }: CommunityPostNotFoundPanelProps) {
  return (
    <section
      className="card card--not-found"
      aria-labelledby="post-not-found-title"
      aria-label="게시글을 찾을 수 없습니다"
    >
      <h1 id="post-not-found-title" className="page-title page-title--compact">
        게시글을 찾을 수 없습니다
      </h1>
      <p className="status-muted">삭제되었거나 존재하지 않는 글입니다.</p>
      <p>
        <GuardedLink to={listHref} className="btn btn-primary">
          목록으로
        </GuardedLink>
      </p>
    </section>
  )
}