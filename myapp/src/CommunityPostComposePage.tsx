import { useEffect } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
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
}

export default function CommunityPostComposePage({ authUser }: Props) {
  const [searchParams] = useSearchParams()
  const navigate = useNavigate()
  const returnPage = parseReturnPageParam(searchParams)

  useEffect(() => {
    if (authUser !== null) {
      return
    }
    setAuthReturnTo(communityComposePath(returnPage))
    dispatchOpenLogin()
  }, [authUser, returnPage])

  function handleCancel() {
    navigate(communityListPath(returnPage))
  }

  function handleSuccess(postId: number) {
    navigate(`/community/posts/${postId}`)
  }

  return (
    <main className="app-main-inner page-community">
      <div className="page-community__top">
        <h1 className="page-title">글 쓰기</h1>
        <Link to={communityListPath(returnPage)} className="btn btn-secondary btn--compact">
          목록으로
        </Link>
      </div>

      {authUser ? (
        <CommunityPostComposeForm
          onCancel={handleCancel}
          onSuccess={(post) => handleSuccess(post.id)}
        />
      ) : (
        <p className="community-hint status-muted">
          로그인하면 글을 작성할 수 있습니다. 상단에서 로그인해 주세요.
        </p>
      )}
    </main>
  )
}