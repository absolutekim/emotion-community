export const NICKNAME_MIN = 2
export const NICKNAME_MAX = 20

export function normalizeNickname(raw: string): string {
  return raw.trim()
}

export function validateNickname(raw: string): string | undefined {
  const nickname = normalizeNickname(raw)
  if (nickname.length < NICKNAME_MIN || nickname.length > NICKNAME_MAX) {
    return `닉네임은 ${NICKNAME_MIN}자 이상 ${NICKNAME_MAX}자 이하여야 합니다.`
  }
  return undefined
}