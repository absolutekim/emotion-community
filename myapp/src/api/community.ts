import { fetchCsrf } from './auth.ts'
import type { CommunityPostImageS3UploadResult } from '../communityImageUpload.ts'

export type CommunityPostResponse = {
  id: number
  title: string
  body: string
  authorUserId: number
  authorDisplayName: string
  createdAt: string
  recommendCount: number
  recommendedByMe: boolean
  imageViewUrl: string | null
  authorTodayEmotion?: string | null
  authorAvatarViewUrl?: string | null
  authorWithdrawn?: boolean
}

export const COMMUNITY_POST_IMAGE_MAX_BYTES = 5 * 1024 * 1024

export type CommunityPostImageUploadResult =
  | { ok: true; uploadId: number; uploadUrl: string }
  | { ok: false; status: number; message: string | null }

export async function requestCommunityPostImageUpload(
  contentType: string,
  contentLength: number,
): Promise<CommunityPostImageUploadResult> {
  try {
    const csrf = await fetchCsrf()
    const response = await fetch('/api/community/posts/images/upload-requests', {
      method: 'POST',
      credentials,
      headers: {
        'Content-Type': 'application/json',
        [csrf.headerName]: csrf.token,
      },
      body: JSON.stringify({ contentType, contentLength }),
    })
    if (response.status === 401) {
      return { ok: false, status: 401, message: null }
    }
    if (response.status === 201) {
      const data = (await response.json()) as { uploadId: number; uploadUrl: string }
      return { ok: true, uploadId: data.uploadId, uploadUrl: data.uploadUrl }
    }
    const message = await readErrorMessage(response)
    return { ok: false, status: response.status, message }
  } catch {
    return { ok: false, status: 0, message: '서버에 연결할 수 없습니다.' }
  }
}

export async function uploadCommunityPostImageToS3(
  uploadUrl: string,
  file: File,
): Promise<CommunityPostImageS3UploadResult> {
  try {
    const response = await fetch(uploadUrl, {
      method: 'PUT',
      headers: { 'Content-Type': file.type },
      body: file,
    })
    if (response.ok) {
      return { ok: true }
    }
    return { ok: false, phase: 'put_http', httpStatus: response.status }
  } catch {
    return { ok: false, phase: 'put_network' }
  }
}

export async function abandonCommunityPostImageUpload(uploadId: number): Promise<void> {
  try {
    const csrf = await fetchCsrf()
    await fetch(`/api/community/posts/images/${uploadId}`, {
      method: 'DELETE',
      credentials,
      headers: { [csrf.headerName]: csrf.token },
    })
  } catch {
    // best effort
  }
}

const credentials = 'include' as const

async function readErrorMessage(response: Response): Promise<string | null> {
  try {
    const body: unknown = await response.json()
    if (typeof body === 'object' && body !== null && 'message' in body) {
      const value = (body as { message: unknown }).message
      return typeof value === 'string' ? value : null
    }
  } catch {
    // ignore
  }
  return null
}

export type MyCommunityPostItem = {
  id: number
  title: string
  createdAt: string
}

export type MyCommunityCommentItem = {
  id: number
  postId: number
  postTitle: string
  bodyPreview: string
  createdAt: string
}

export type CommunityReplyNotificationItem = {
  id: number
  read: boolean
  actorDisplayName: string
  postTitle: string
  createdAt: string
  navigable: boolean
  postId: number | null
  replyCommentId: number | null
}

export type NotificationListResult =
  | { ok: true; data: CommunityReplyNotificationItem[] }
  | { ok: false; status: number }

export type MarkNotificationReadResult =
  | { ok: true; data: CommunityReplyNotificationItem }
  | { ok: false; status: number }

export type MyCommunityListResult<T> =
  | { ok: true; data: T[] }
  | { ok: false; status: number }

export async function fetchMyCommunityPosts(): Promise<MyCommunityListResult<MyCommunityPostItem>> {
  try {
    const response = await fetch('/api/community/me/posts', { credentials })
    if (response.status === 401) {
      return { ok: false, status: 401 }
    }
    if (!response.ok) {
      return { ok: false, status: response.status }
    }
    return { ok: true, data: (await response.json()) as MyCommunityPostItem[] }
  } catch {
    return { ok: false, status: 0 }
  }
}

export async function fetchCommunityReplyNotifications(): Promise<NotificationListResult> {
  try {
    const response = await fetch('/api/community/notifications', { credentials })
    if (response.status === 401) {
      return { ok: false, status: 401 }
    }
    if (!response.ok) {
      return { ok: false, status: response.status }
    }
    return { ok: true, data: (await response.json()) as CommunityReplyNotificationItem[] }
  } catch {
    return { ok: false, status: 0 }
  }
}

export async function markCommunityReplyNotificationRead(
  id: number,
): Promise<MarkNotificationReadResult> {
  try {
    const csrf = await fetchCsrf()
    const response = await fetch(`/api/community/notifications/${id}/read`, {
      method: 'POST',
      credentials,
      headers: {
        'Content-Type': 'application/json',
        [csrf.headerName]: csrf.token,
      },
    })
    if (response.status === 401) {
      return { ok: false, status: 401 }
    }
    if (!response.ok) {
      return { ok: false, status: response.status }
    }
    return { ok: true, data: (await response.json()) as CommunityReplyNotificationItem }
  } catch {
    return { ok: false, status: 0 }
  }
}

export async function fetchMyCommunityComments(): Promise<MyCommunityListResult<MyCommunityCommentItem>> {
  try {
    const response = await fetch('/api/community/me/comments', { credentials })
    if (response.status === 401) {
      return { ok: false, status: 401 }
    }
    if (!response.ok) {
      return { ok: false, status: response.status }
    }
    return { ok: true, data: (await response.json()) as MyCommunityCommentItem[] }
  } catch {
    return { ok: false, status: 0 }
  }
}

export type CommunityPostSummaryResponse = {
  id: number
  title: string
  authorDisplayName: string
  createdAt: string
  /** present when the list API includes it; never fetched per row on the client */
  commentCount?: number
  authorTodayEmotion?: string | null
  authorAvatarViewUrl?: string | null
  authorWithdrawn?: boolean
}

export type CommunityPostListPage = {
  items: CommunityPostSummaryResponse[]
  hasMore: boolean
  hasMoreNewer?: boolean | null
  page: number
  pageSize: number
  totalCount: number
  totalPages: number
}

export type CommunityPostPageOptions = {
  page?: number
  limit?: number
  focusPostId?: number
}

export type CommunityPostPageResult =
  | { ok: true; data: CommunityPostListPage }
  | { ok: false; status: number }

export type FetchCommunityPostResult =
  | { ok: true; data: CommunityPostResponse }
  | { ok: false; status: number }

export async function fetchCommunityPostById(id: number): Promise<FetchCommunityPostResult> {
  try {
    const response = await fetch(`/api/community/posts/${id}`, { credentials })
    if (response.status === 404) {
      return { ok: false, status: 404 }
    }
    if (!response.ok) {
      return { ok: false, status: response.status }
    }
    return { ok: true, data: (await response.json()) as CommunityPostResponse }
  } catch {
    return { ok: false, status: 0 }
  }
}

export async function fetchCommunityPostsPage(
  options?: CommunityPostPageOptions,
): Promise<CommunityPostPageResult> {
  try {
    const params = new URLSearchParams()
    const limit = options?.limit ?? 20
    params.set('limit', String(limit))
    params.set('page', String(options?.page ?? 1))
    if (options?.focusPostId != null) {
      params.set('focusPostId', String(options.focusPostId))
    }
    const response = await fetch(`/api/community/posts?${params.toString()}`, { credentials })
    if (!response.ok) {
      return { ok: false, status: response.status }
    }
    return { ok: true, data: (await response.json()) as CommunityPostListPage }
  } catch {
    return { ok: false, status: 0 }
  }
}

export type CreateCommunityPostResult =
  | { ok: true; data: CommunityPostResponse }
  | { ok: false; status: number; message: string | null }

export async function createCommunityPost(
  title: string,
  body: string,
  imageUploadId?: number | null,
): Promise<CreateCommunityPostResult> {
  try {
    const csrf = await fetchCsrf()
    const payload: { title: string; body: string; imageUploadId?: number } = { title, body }
    if (imageUploadId != null) {
      payload.imageUploadId = imageUploadId
    }
    const response = await fetch('/api/community/posts', {
      method: 'POST',
      credentials,
      headers: {
        'Content-Type': 'application/json',
        [csrf.headerName]: csrf.token,
      },
      body: JSON.stringify(payload),
    })
    if (response.status === 201) {
      return { ok: true, data: (await response.json()) as CommunityPostResponse }
    }
    let message: string | null = null
    try {
      const data: unknown = await response.json()
      if (typeof data === 'object' && data !== null && 'message' in data) {
        const value = (data as { message: unknown }).message
        message = typeof value === 'string' ? value : null
      }
    } catch {
      // ignore
    }
    if (response.status === 400) {
      return { ok: false, status: 400, message: '제목과 본문을 입력해 주세요.' }
    }
    return { ok: false, status: response.status, message: message ?? '게시글 작성에 실패했습니다.' }
  } catch {
    return { ok: false, status: 0, message: '서버에 연결할 수 없습니다.' }
  }
}

type MutationFailure = {
  ok: false
  status: number
  message: string | null
}

type MutationSuccess<T> = {
  ok: true
  data: T
}

export type UpdateCommunityPostResult = MutationSuccess<CommunityPostResponse> | MutationFailure
export type DeleteCommunityPostResult = { ok: true } | MutationFailure

export async function updateCommunityPost(
  id: number,
  title: string,
  body: string,
): Promise<UpdateCommunityPostResult> {
  try {
    const csrf = await fetchCsrf()
    const response = await fetch(`/api/community/posts/${id}`, {
      method: 'PUT',
      credentials,
      headers: {
        'Content-Type': 'application/json',
        [csrf.headerName]: csrf.token,
      },
      body: JSON.stringify({ title, body }),
    })
    if (response.ok) {
      return { ok: true, data: (await response.json()) as CommunityPostResponse }
    }
    const message = await readErrorMessage(response)
    if (response.status === 400) {
      return { ok: false, status: 400, message: '제목과 본문을 입력해 주세요.' }
    }
    if (response.status === 404) {
      return { ok: false, status: 404, message: '게시글을 찾을 수 없습니다.' }
    }
    return { ok: false, status: response.status, message: message ?? '게시글 수정에 실패했습니다.' }
  } catch {
    return { ok: false, status: 0, message: '서버에 연결할 수 없습니다.' }
  }
}

export type CommunityPostCommentResponse = {
  id: number
  postId: number
  parentId: number | null
  body: string
  authorUserId: number
  authorDisplayName: string
  createdAt: string
  deleted: boolean
  authorTodayEmotion?: string | null
  authorAvatarViewUrl?: string | null
  authorWithdrawn?: boolean
}

export async function fetchCommunityPostComments(
  postId: number,
): Promise<CommunityPostCommentResponse[]> {
  const response = await fetch(`/api/community/posts/${postId}/comments`, { credentials })
  if (!response.ok) {
    throw new Error('community-comments-failed')
  }
  return (await response.json()) as CommunityPostCommentResponse[]
}

export type CreateCommunityPostCommentResult =
  | { ok: true; data: CommunityPostCommentResponse }
  | MutationFailure

export type UpdateCommunityPostCommentResult =
  | { ok: true; data: CommunityPostCommentResponse }
  | MutationFailure

export async function createCommunityPostComment(
  postId: number,
  body: string,
  parentId?: number | null,
): Promise<CreateCommunityPostCommentResult> {
  try {
    const csrf = await fetchCsrf()
    const payload: { body: string; parentId?: number } = { body }
    if (parentId != null) {
      payload.parentId = parentId
    }
    const response = await fetch(`/api/community/posts/${postId}/comments`, {
      method: 'POST',
      credentials,
      headers: {
        'Content-Type': 'application/json',
        [csrf.headerName]: csrf.token,
      },
      body: JSON.stringify(payload),
    })
    if (response.status === 201) {
      return { ok: true, data: (await response.json()) as CommunityPostCommentResponse }
    }
    const message = await readErrorMessage(response)
    if (response.status === 400) {
      return { ok: false, status: 400, message: '댓글 내용을 입력해 주세요.' }
    }
    if (response.status === 404) {
      return { ok: false, status: 404, message: '게시글을 찾을 수 없습니다.' }
    }
    return { ok: false, status: response.status, message: message ?? '댓글 작성에 실패했습니다.' }
  } catch {
    return { ok: false, status: 0, message: '서버에 연결할 수 없습니다.' }
  }
}

export async function updateCommunityPostComment(
  commentId: number,
  body: string,
): Promise<UpdateCommunityPostCommentResult> {
  try {
    const csrf = await fetchCsrf()
    const response = await fetch(`/api/community/comments/${commentId}`, {
      method: 'PUT',
      credentials,
      headers: {
        'Content-Type': 'application/json',
        [csrf.headerName]: csrf.token,
      },
      body: JSON.stringify({ body }),
    })
    if (response.ok) {
      return { ok: true, data: (await response.json()) as CommunityPostCommentResponse }
    }
    const message = await readErrorMessage(response)
    if (response.status === 400) {
      return { ok: false, status: 400, message: '댓글 내용을 입력해 주세요.' }
    }
    if (response.status === 404) {
      return { ok: false, status: 404, message: '댓글을 찾을 수 없습니다.' }
    }
    return { ok: false, status: response.status, message: message ?? '댓글 수정에 실패했습니다.' }
  } catch {
    return { ok: false, status: 0, message: '서버에 연결할 수 없습니다.' }
  }
}

export type DeleteCommunityPostCommentResult = { ok: true } | MutationFailure

export async function deleteCommunityPostComment(
  commentId: number,
): Promise<DeleteCommunityPostCommentResult> {
  try {
    const csrf = await fetchCsrf()
    const response = await fetch(`/api/community/comments/${commentId}`, {
      method: 'DELETE',
      credentials,
      headers: {
        'Content-Type': 'application/json',
        [csrf.headerName]: csrf.token,
      },
    })
    if (response.status === 204) {
      return { ok: true }
    }
    const message = await readErrorMessage(response)
    if (response.status === 404) {
      return { ok: false, status: 404, message: '댓글을 찾을 수 없습니다.' }
    }
    return { ok: false, status: response.status, message: message ?? '댓글 삭제에 실패했습니다.' }
  } catch {
    return { ok: false, status: 0, message: '서버에 연결할 수 없습니다.' }
  }
}

export type RecommendCommunityPostResult = { ok: true } | MutationFailure

export async function recommendCommunityPost(id: number): Promise<RecommendCommunityPostResult> {
  try {
    const csrf = await fetchCsrf()
    const response = await fetch(`/api/community/posts/${id}/recommend`, {
      method: 'POST',
      credentials,
      headers: {
        'Content-Type': 'application/json',
        [csrf.headerName]: csrf.token,
      },
    })
    if (response.status === 204) {
      return { ok: true }
    }
    const message = await readErrorMessage(response)
    if (response.status === 404) {
      return { ok: false, status: 404, message: '게시글을 찾을 수 없습니다.' }
    }
    return { ok: false, status: response.status, message: message ?? '추천에 실패했습니다.' }
  } catch {
    return { ok: false, status: 0, message: '서버에 연결할 수 없습니다.' }
  }
}

export async function cancelCommunityPostRecommend(id: number): Promise<RecommendCommunityPostResult> {
  try {
    const csrf = await fetchCsrf()
    const response = await fetch(`/api/community/posts/${id}/recommend`, {
      method: 'DELETE',
      credentials,
      headers: {
        'Content-Type': 'application/json',
        [csrf.headerName]: csrf.token,
      },
    })
    if (response.status === 204) {
      return { ok: true }
    }
    const message = await readErrorMessage(response)
    if (response.status === 404) {
      return { ok: false, status: 404, message: '게시글을 찾을 수 없습니다.' }
    }
    return { ok: false, status: response.status, message: message ?? '추천 취소에 실패했습니다.' }
  } catch {
    return { ok: false, status: 0, message: '서버에 연결할 수 없습니다.' }
  }
}

export async function deleteCommunityPost(id: number): Promise<DeleteCommunityPostResult> {
  try {
    const csrf = await fetchCsrf()
    const response = await fetch(`/api/community/posts/${id}`, {
      method: 'DELETE',
      credentials,
      headers: {
        'Content-Type': 'application/json',
        [csrf.headerName]: csrf.token,
      },
    })
    if (response.status === 204) {
      return { ok: true }
    }
    const message = await readErrorMessage(response)
    if (response.status === 404) {
      return { ok: false, status: 404, message: '게시글을 찾을 수 없습니다.' }
    }
    return { ok: false, status: response.status, message: message ?? '게시글 삭제에 실패했습니다.' }
  } catch {
    return { ok: false, status: 0, message: '서버에 연결할 수 없습니다.' }
  }
}