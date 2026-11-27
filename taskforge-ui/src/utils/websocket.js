/**
 * 站内 WebSocket：connect / close / 有限次重连。
 * URL: (ws|wss)://{host}{base}/websocket/message?token=JWT
 */

let socket = null
let manualClose = false
let retry = 0
let heartbeatTimer = null
const MAX_RETRY = 5

function buildUrl(token) {
  const base = import.meta.env.VITE_APP_BASE_API || ''
  const proto = location.protocol === 'https:' ? 'wss:' : 'ws:'
  const path = `${base}/websocket/message?token=${encodeURIComponent(token)}`
  return `${proto}//${location.host}${path}`
}

function clearHeartbeat() {
  if (heartbeatTimer) {
    clearInterval(heartbeatTimer)
    heartbeatTimer = null
  }
}

/**
 * @param {string} token
 * @param {{ onMessage: (data: any) => void, onOpen?: () => void, onClose?: () => void, onRetryExhausted?: () => void }} handlers
 */
export function connectWs(token, handlers) {
  if (!token) return
  manualClose = false
  closeWs()
  manualClose = false

  const url = buildUrl(token)
  socket = new WebSocket(url)

  socket.onopen = () => {
    retry = 0
    clearHeartbeat()
    heartbeatTimer = setInterval(() => {
      if (socket && socket.readyState === WebSocket.OPEN) {
        socket.send('ping')
      }
    }, 30000)
    handlers.onOpen?.()
  }

  socket.onmessage = (ev) => {
    const raw = ev.data
    if (raw === 'pong') return
    try {
      const data = JSON.parse(raw)
      if (data.type === 'connected') return
      handlers.onMessage?.(data)
    } catch {
      // 非 JSON 忽略
    }
  }

  socket.onclose = () => {
    clearHeartbeat()
    handlers.onClose?.()
    socket = null
    if (!manualClose && retry < MAX_RETRY) {
      const delay = Math.min(1000 * 2 ** retry, 15000)
      retry += 1
      setTimeout(() => connectWs(token, handlers), delay)
    } else if (!manualClose && retry >= MAX_RETRY) {
      handlers.onRetryExhausted?.()
    }
  }

  socket.onerror = () => {
    // onclose 会接着走重连
  }
}

export function closeWs() {
  manualClose = true
  clearHeartbeat()
  if (socket) {
    try {
      socket.close()
    } catch {
      /* ignore */
    }
    socket = null
  }
}
