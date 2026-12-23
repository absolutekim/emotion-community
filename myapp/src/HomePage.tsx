import GuardedLink from './GuardedLink.tsx'
import HomeBrandScene from './HomeBrandScene.tsx'
import { useAppShell } from './appShellContext.tsx'

export default function HomePage() {
  const { authUser } = useAppShell()
  const isLoggedIn = authUser !== null

  return (
    <main className="app-main-inner home-page">
      <div className="home-page__inner">
        <div className="home-hero">
          <h1 className="home-hero__title">
            <span className="home-hero__title-row">일기로 대표 감정을</span>
            <span className="home-hero__title-row">확인해요</span>
          </h1>
          <p className="home-hero__lead">
            한국어 일기 본문을 분석해 <strong>오늘의 대표 감정</strong>을 보여 주는 서비스예요.
            {isLoggedIn
              ? ' 마이페이지에서 일기를 저장하고 감정 달력으로 돌아볼 수 있어요.'
              : ' 로그인 없이 마이페이지에서 감정 분석을 체험할 수 있어요.'}
          </p>
        </div>

        <section className="home-actions" aria-label="시작하기">
          <GuardedLink
            to="/mypage"
            className="btn btn-primary btn--emphasis home-actions__cta"
          >
            {isLoggedIn ? '일기 쓰기' : '대표 감정 체험하기'}
          </GuardedLink>
          {!isLoggedIn && (
            <p className="home-actions__hint">체험한 일기는 저장되지 않아요.</p>
          )}
          <p className="home-actions__secondary">
            <GuardedLink to="/community" className="home-link">
              커뮤니티 둘러보기
            </GuardedLink>
          </p>
        </section>

        <p className="home-emotion-public">
          <strong>오늘의 감정 공개</strong>를 켜면 커뮤니티에 대표 감정만 표시돼요. 일기 본문은 비공개로
          남아요.
        </p>

        <HomeBrandScene />
      </div>
    </main>
  )
}