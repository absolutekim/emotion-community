let bypassDepth = 0

export function withUnsavedLeaveBypass<T>(fn: () => T): T {
  bypassDepth += 1
  try {
    return fn()
  } finally {
    bypassDepth -= 1
  }
}

export function isUnsavedLeaveBypassed(): boolean {
  return bypassDepth > 0
}