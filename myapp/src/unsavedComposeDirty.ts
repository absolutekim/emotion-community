/** Trim-aware dirty checks for compose / edit surfaces. */

export function isTextDirty(current: string, baseline: string): boolean {
  return current.trim() !== baseline.trim()
}

export function hasMeaningfulText(...parts: string[]): boolean {
  return parts.some((part) => part.trim().length > 0)
}

export function isDiaryComposeDirty(content: string): boolean {
  return hasMeaningfulText(content)
}

export function isCommunityPostComposeDirty(
  title: string,
  body: string,
  hasAttachmentChange: boolean,
): boolean {
  return hasMeaningfulText(title, body) || hasAttachmentChange
}

export function hasCommunityPostComposeAttachment(
  imageFile: File | null,
  imagePreviewUrl: string | null,
  pendingUploadId: number | null,
): boolean {
  return imageFile !== null || imagePreviewUrl !== null || pendingUploadId !== null
}