import { handleProtectedApiFailure } from './authProtectedApi.ts'

type FailedApiResult = {
  ok: false
  status: number
  message?: string | null
}

export async function handleProfileApiFailure(
  result: FailedApiResult,
  onProtectedAuthLost: () => void,
): Promise<boolean> {
  if (await handleProtectedApiFailure(result.status, result.message ?? null)) {
    onProtectedAuthLost()
    return true
  }
  return false
}