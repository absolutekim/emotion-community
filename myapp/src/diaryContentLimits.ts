/** Must match backend `diary.content.max-chars` default (application.properties). */
export const DIARY_CONTENT_MAX_CHARS = 4000

export function diaryContentTooLong(trimmedLength: number): boolean {
  return trimmedLength > DIARY_CONTENT_MAX_CHARS
}