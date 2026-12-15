import GuardedLink from './GuardedLink.tsx'

export default function NotFoundPage() {
  return (
    <main className="app-main-inner page-not-found">
      <section className="card card--not-found" aria-labelledby="not-found-title">
        <h1 id="not-found-title" className="page-title">
          페이지를 찾을 수 없습니다
        </h1>
        <p className="status-muted">요청한 주소가 없거나 이동되었을 수 있습니다.</p>
        <p>
          <GuardedLink to="/" className="btn btn-primary">
            홈으로
          </GuardedLink>
        </p>
      </section>
    </main>
  )
}