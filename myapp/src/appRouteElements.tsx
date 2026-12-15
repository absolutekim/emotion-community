import { Suspense, lazy } from 'react'
import CommunityPage from './CommunityPage.tsx'
import CommunityPostComposePage from './CommunityPostComposePage.tsx'
import CommunityPostDetailPage from './CommunityPostDetailPage.tsx'
import DiaryPage from './DiaryPage.tsx'
import HomePage from './HomePage.tsx'
import NotFoundPage from './NotFoundPage.tsx'
import { useAppShell } from './appShellContext.tsx'

const EmotionMotionPreviewPage = lazy(() => import('./EmotionMotionPreviewPage.tsx'))

export function HomeRoute() {
  return <HomePage />
}

export function NotFoundRoute() {
  return <NotFoundPage />
}

export function MypageRoute() {
  const shell = useAppShell()
  return (
    <DiaryPage
      authUser={shell.authUser}
      onAuthUserChange={(user) => shell.onAuthChange(user)}
      onProtectedAuthLost={shell.onProtectedAuthLost}
      onPasswordChangeSuccess={shell.onPasswordChangeSuccess}
      onWithdrawSuccess={shell.onWithdrawSuccess}
      registerClear={shell.registerClearDiary}
      registerStashDraft={shell.registerStashDiaryDraft}
      onShowToast={shell.showAppToast}
    />
  )
}

export function CommunityRoute() {
  const shell = useAppShell()
  return <CommunityPage authUser={shell.authUser} />
}

export function CommunityComposeRoute() {
  const shell = useAppShell()
  return (
    <CommunityPostComposePage
      authUser={shell.authUser}
      authReady={shell.authReady}
      onProtectedAuthLost={shell.onProtectedAuthLost}
    />
  )
}

export function CommunityPostDetailRoute() {
  const shell = useAppShell()
  return (
    <CommunityPostDetailPage
      authUser={shell.authUser}
      onProtectedAuthLost={shell.onProtectedAuthLost}
      onShowToast={shell.showAppToast}
    />
  )
}

export function DevEmotionMotionPreviewRoute() {
  return (
    <Suspense fallback={null}>
      <EmotionMotionPreviewPage />
    </Suspense>
  )
}