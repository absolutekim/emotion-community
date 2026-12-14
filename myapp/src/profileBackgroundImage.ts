/** Longest edge for client-side resize before background upload (mypage hero). */
export const PROFILE_BACKGROUND_MAX_EDGE_PX = 1920

export async function prepareProfileBackgroundFile(file: File): Promise<File> {
  if (file.type !== 'image/jpeg' && file.type !== 'image/png') {
    return file
  }

  let bitmap: ImageBitmap
  try {
    bitmap = await createImageBitmap(file)
  } catch {
    return file
  }

  const longest = Math.max(bitmap.width, bitmap.height)
  const scale = Math.min(1, PROFILE_BACKGROUND_MAX_EDGE_PX / longest)
  if (scale >= 1 && file.type === 'image/jpeg' && file.size <= 5 * 1024 * 1024) {
    bitmap.close()
    return file
  }

  const width = Math.max(1, Math.round(bitmap.width * scale))
  const height = Math.max(1, Math.round(bitmap.height * scale))
  const canvas = document.createElement('canvas')
  canvas.width = width
  canvas.height = height
  const ctx = canvas.getContext('2d')
  if (!ctx) {
    bitmap.close()
    return file
  }
  ctx.drawImage(bitmap, 0, 0, width, height)
  bitmap.close()

  const outputType = file.type === 'image/png' ? 'image/png' : 'image/jpeg'
  const quality = outputType === 'image/jpeg' ? 0.88 : undefined
  const blob = await new Promise<Blob | null>((resolve) => {
    canvas.toBlob((result) => resolve(result), outputType, quality)
  })
  if (!blob) {
    return file
  }
  const baseName = file.name.replace(/\.[^.]+$/, '') || 'background'
  const ext = outputType === 'image/png' ? 'png' : 'jpg'
  return new File([blob], `${baseName}-resized.${ext}`, { type: outputType })
}