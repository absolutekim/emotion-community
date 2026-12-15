import { execSync } from 'node:child_process'
import type { Page } from '@playwright/test'

const REDIS_CONTAINER = 'emotion-community-redis-1'

function sessionRedisKeys(sessionId: string): string[] {
  return [
    `spring:session:sessions:${sessionId}`,
    `spring:session:sessions:expires:${sessionId}`,
  ]
}

function decodeSpringSessionId(cookieValue: string): string {
  try {
    return Buffer.from(cookieValue, 'base64').toString('utf8')
  } catch {
    return cookieValue
  }
}

export async function invalidateServerSessionKeepingBrowserCookies(page: Page): Promise<void> {
  const cookies = await page.context().cookies('http://localhost:9080')
  const session = cookies.find((c) => c.name === 'SESSION')
  if (!session?.value) {
    throw new Error('SESSION cookie not found')
  }

  const sessionId = decodeSpringSessionId(session.value)
  for (const key of sessionRedisKeys(sessionId)) {
    try {
      execSync(`docker exec ${REDIS_CONTAINER} redis-cli DEL "${key}"`, { stdio: 'pipe' })
    } catch {
      // key may already be missing
    }
  }
}