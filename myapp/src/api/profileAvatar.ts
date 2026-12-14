import { fetchCsrf } from './auth.ts'
import type { UserResponse } from './auth.ts'
import type { CommunityPostImageS3UploadResult } from '../communityImageUpload.ts'

export const PROFILE_AVATAR_MAX_BYTES = 5 * 1024 * 1024

const credentials = 'include' as const

type ApiFailure = {
  ok: false
  status: number
  message: string | null
}

type ApiSuccess<T> = {
  ok: true
  data: T
}

export type ProfileAvatarActionResult<T> = ApiSuccess<T> | ApiFailure

export type ProfileAvatarUploadRequestResult =
  | { ok: true; uploadId: number; uploadUrl: string }
  | { ok: false; status: number; message: string | null }

async function readMessage(response: Response): Promise<string | null> {
  try {
    const data: unknown = await response.json()
    if (typeof data === 'object' && data !== null && 'message' in data) {
      const message = (data as { message: unknown }).message
      return typeof message === 'string' ? message : null
    }
  } catch {
    // ignore
  }
  return null
}

export async function requestProfileAvatarUpload(
  contentType: string,
  contentLength: number,
): Promise<ProfileAvatarUploadRequestResult> {
  try {
    const csrf = await fetchCsrf()
    const response = await fetch('/api/auth/profile/avatar/upload-requests', {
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
    const message = await readMessage(response)
    return { ok: false, status: response.status, message }
  } catch {
    return { ok: false, status: 0, message: '서버에 연결할 수 없습니다.' }
  }
}

export async function uploadProfileAvatarToS3(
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

export async function attachProfileAvatar(uploadId: number): Promise<ProfileAvatarActionResult<UserResponse>> {
  try {
    const csrf = await fetchCsrf()
    const response = await fetch('/api/auth/profile/avatar/attach', {
      method: 'POST',
      credentials,
      headers: {
        'Content-Type': 'application/json',
        [csrf.headerName]: csrf.token,
      },
      body: JSON.stringify({ uploadId }),
    })
    if (response.ok) {
      return { ok: true, data: (await response.json()) as UserResponse }
    }
    return { ok: false, status: response.status, message: await readMessage(response) }
  } catch {
    return { ok: false, status: 0, message: '서버에 연결할 수 없습니다.' }
  }
}

export async function removeProfileAvatar(): Promise<ProfileAvatarActionResult<UserResponse>> {
  try {
    const csrf = await fetchCsrf()
    const response = await fetch('/api/auth/profile/avatar', {
      method: 'DELETE',
      credentials,
      headers: { [csrf.headerName]: csrf.token },
    })
    if (response.ok) {
      return { ok: true, data: (await response.json()) as UserResponse }
    }
    return { ok: false, status: response.status, message: await readMessage(response) }
  } catch {
    return { ok: false, status: 0, message: '서버에 연결할 수 없습니다.' }
  }
}

export async function abandonProfileAvatarUpload(uploadId: number): Promise<void> {
  try {
    const csrf = await fetchCsrf()
    await fetch(`/api/auth/profile/avatar/uploads/${uploadId}`, {
      method: 'DELETE',
      credentials,
      headers: { [csrf.headerName]: csrf.token },
    })
  } catch {
    // best effort
  }
}