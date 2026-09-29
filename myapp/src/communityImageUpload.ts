export type CommunityPostImageS3UploadResult =
  | { ok: true }
  | { ok: false; phase: 'put_http'; httpStatus: number }
  | { ok: false; phase: 'put_network' }

export function communityImageUploadUserMessage(result: CommunityPostImageS3UploadResult): string {
  if (result.ok) return ''
  if (result.phase === 'put_http') {
    return `이미지를 저장소에 올리지 못했습니다. (S3 PUT HTTP ${result.httpStatus})`
  }
  return (
    '이미지를 저장소에 올리지 못했습니다. ' +
    '개발자 도구 Network에서 S3로 가는 OPTIONS가 403이면 버킷 CORS(Origin http://localhost:5173, PUT)를 확인하세요.'
  )
}