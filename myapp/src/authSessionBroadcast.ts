const CHANNEL_NAME = 'ec-auth-session-sync'

export type AuthSessionBroadcastPayload = {
  type: 'auth-sync'
  sourceTabId: string
}

export type AuthSessionBroadcastApi = {
  postAuthSync: () => void
  dispose: () => void
}

function createTabId(): string {
  if (typeof crypto !== 'undefined' && 'randomUUID' in crypto) {
    return crypto.randomUUID()
  }
  return `tab_${Date.now()}_${Math.random().toString(36).slice(2)}`
}

export function createAuthSessionBroadcast(
  onAuthSyncFromOtherTab: () => void,
): AuthSessionBroadcastApi {
  const tabId = createTabId()
  let handlingRemoteSync = false

  const channel =
    typeof BroadcastChannel !== 'undefined' ? new BroadcastChannel(CHANNEL_NAME) : null

  const onMessage = (event: MessageEvent<AuthSessionBroadcastPayload>) => {
    const data = event.data
    if (!data || data.type !== 'auth-sync' || data.sourceTabId === tabId) {
      return
    }
    handlingRemoteSync = true
    try {
      onAuthSyncFromOtherTab()
    } finally {
      handlingRemoteSync = false
    }
  }

  if (channel) {
    channel.addEventListener('message', onMessage)
  }

  return {
    postAuthSync() {
      if (handlingRemoteSync || !channel) {
        return
      }
      const payload: AuthSessionBroadcastPayload = { type: 'auth-sync', sourceTabId: tabId }
      channel.postMessage(payload)
    },
    dispose() {
      if (channel) {
        channel.removeEventListener('message', onMessage)
        channel.close()
      }
    },
  }
}