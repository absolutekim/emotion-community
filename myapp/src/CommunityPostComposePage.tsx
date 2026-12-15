import { useEffect } from 'react'
import { useSearchParams } from 'react-router-dom'
import GuardedLink from './GuardedLink.tsx'
import { useGuardedNavigate } from './useGuardedNavigate.ts'
import { withUnsavedLeaveBypass } from './unsavedLeaveBypass.ts'
import { useNavigate } from 'react-router-dom'
import type { UserResponse } from './api/auth.ts'
import {
  communityComposePath,
  communityListPath,
  parseReturnPageParam,
} from './communityComposeRoutes.ts'
import { dispatchOpenLogin, setAuthReturnTo } from './authReturnNavigation.ts'
import CommunityPostComposeForm from './CommunityPostComposeForm.tsx'

type Props = {
  authUser: UserResponse | null
  authReady: boolean
  onProtectedAuthLost: () => void
}

export default function CommunityPostComposePage({
  authUser,
  authReady,
  onProtectedAuthLost,
}: Props) {
  const [searchParams] = useSearchParams()
  const navigate = useGuardedNavigate()
  const navigateImmediate = useNavigate()
  const returnPage = parseReturnPageParam(searchParams)

  useEffect(() => {
    if (!authReady || authUser !== null) {
      return
    }
    setAuthReturnTo(communityComposePath(returnPage))
    dispatchOpenLogin()
  }, [authReady, authUser, returnPage])

  function handleCancel() {
    navigate(communityListPath(returnPage))
  }

  function handleSuccess(postId: number) {
    withUnsavedLeaveBypass(() => {
      navigateImmediate(`/community/posts/${postId}`)
    })
  }

  return (
    <main className="app-main-inner page-community page-community--compose">
      <header className="community-list-head community-list-head--compose">
        <h1 className="community-list-head__title">글 쓰기</h1>
        <GuardedLink to={communityListPath(returnPage)} className="community-back-link">
          목록으로
        </GuardedLink>
      </header>

      {authUser ? (
        <CommunityPostComposeForm
          authUserId={authUser.id}
          onCancel={handleCancel}
          onSuccess={(post) => handleSuccess(post.id)}
          onProtectedAuthLost={onProtectedAuthLost}
        />
      ) : !authReady ? (
        <p className="status-muted community-board__status" aria-busy="true">
          계정 확인 중…
        </p>
      ) : (
        <p className="community-hint status-muted">
          로그인하면 글을 작성할 수 있습니다. 상단에서 로그인해 주세요.
        </p>
      )}
    </main>
  )
}