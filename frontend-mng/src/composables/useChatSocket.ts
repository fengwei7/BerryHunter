import { ref } from 'vue'
import { getToken } from '@/api/http'
import type { MessageVO } from '@/api/types'

/**
 * Chat WebSocket 传输层（单例、与业务解耦）
 * <p>
 * 只负责：连接 / 指数退避重连 / 心跳与半开检测 / ACK 等待 / 帧路由。
 * 业务状态一律由 stores/chat.ts 通过 handlers 回调接管。
 */
export interface ChatWsHandlers {
  /** 新消息（msg.new，含发送者其他端与 tip） */
  onMessage: (msg: MessageVO) => void
  /** 消息撤回（msg.recalled） */
  onRecalled: (conversationCode: string, messageCode: string) => void
  /** 会话解散/被移出（conv.dissolved / conv.removed） */
  onConvEvent: (conversationCode: string) => void
  /** 单聊已读回执（read.update） */
  onReadUpdate: (conversationCode: string, userCode: string, readSeq: number) => void
  /** 重连成功（用于触发增量补偿） */
  onReconnected: () => void
  /** 账号会话回收（kick：禁用/删除/改密/登出） */
  onKicked: (reason: string) => void
}

interface PendingAck {
  resolve: () => void
  reject: (reason: string) => void
  timer: number
}

const HEARTBEAT_INTERVAL = 30_000
const PONG_TIMEOUT = 70_000
const MAX_RECONNECT_DELAY = 30_000

const connected = ref(false)

let ws: WebSocket | null = null
let handlers: ChatWsHandlers | null = null
let closedByUser = false
let hasConnected = false
let reconnectTimer: number | null = null
let reconnectAttempts = 0
let heartbeatTimer: number | null = null
let lastPongAt = 0
const pendingAcks = new Map<string, PendingAck>()

function isOpen(): boolean {
  return ws !== null && ws.readyState === WebSocket.OPEN
}

function send(type: string, data: unknown) {
  if (isOpen()) {
    ws!.send(JSON.stringify({ type, data }))
  }
}

function doConnect() {
  const token = getToken()
  if (!token || closedByUser) return
  // 先关闭旧连接，避免事件残留与单实例多 socket
  closeSocket()
  const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
  const socket = new WebSocket(`${protocol}//${window.location.host}/ws/chat?token=${token}`)
  ws = socket

  socket.onopen = () => {
    connected.value = true
    reconnectAttempts = 0
    lastPongAt = Date.now()
    startHeartbeat()
    if (hasConnected) {
      handlers?.onReconnected()
    }
    hasConnected = true
  }

  socket.onmessage = (event) => {
    let frame: { type: string; data: unknown }
    try {
      frame = JSON.parse(event.data as string) as { type: string; data: unknown }
    } catch {
      return // 非 JSON 帧（代理错误页/异常文本）直接忽略
    }
    if (frame.type === 'pong') {
      lastPongAt = Date.now()
      return
    }
    handleFrame(frame.type, frame.data)
  }

  socket.onclose = () => {
    connected.value = false
    stopHeartbeat()
    if (ws === socket) ws = null
    rejectAllPending('disconnected')
    if (closedByUser) return
    scheduleReconnect()
  }

  socket.onerror = () => {
    // 统一交由 onclose 处理重连
    connected.value = false
  }
}

function handleFrame(type: string, data: unknown) {
  switch (type) {
    case 'msg.ack': {
      const ack = data as { clientMsgId: string }
      const pending = pendingAcks.get(ack.clientMsgId)
      if (pending) {
        clearTimeout(pending.timer)
        pendingAcks.delete(ack.clientMsgId)
        pending.resolve()
      }
      break
    }
    case 'msg.new':
      handlers?.onMessage(data as MessageVO)
      break
    case 'msg.recalled': {
      const ev = data as { conversationCode: string; messageCode: string }
      handlers?.onRecalled(ev.conversationCode, ev.messageCode)
      break
    }
    case 'read.update': {
      const ev = data as { conversationCode: string; userCode: string; readSeq: number }
      handlers?.onReadUpdate(ev.conversationCode, ev.userCode, ev.readSeq)
      break
    }
    case 'conv.dissolved':
    case 'conv.removed': {
      const ev = data as { conversationCode: string }
      handlers?.onConvEvent(ev.conversationCode)
      break
    }
    case 'kick': {
      const ev = data as { reason: string }
      closedByUser = true
      handlers?.onKicked(ev.reason)
      closeSocket()
      break
    }
    case 'error': {
      const err = data as { message: string; clientMsgId?: string }
      if (err.clientMsgId) {
        const pending = pendingAcks.get(err.clientMsgId)
        if (pending) {
          clearTimeout(pending.timer)
          pendingAcks.delete(err.clientMsgId)
          pending.reject(err.message)
        }
      }
      break
    }
  }
}

/** 指数退避重连（1s→30s，带抖动），服务端故障时避免同频风暴 */
function scheduleReconnect() {
  if (reconnectTimer || closedByUser) return
  const delay = Math.min(1000 * 2 ** reconnectAttempts, MAX_RECONNECT_DELAY) + Math.random() * 500
  reconnectAttempts += 1
  reconnectTimer = window.setTimeout(() => {
    reconnectTimer = null
    if (!closedByUser) doConnect()
  }, delay)
}

function startHeartbeat() {
  stopHeartbeat()
  heartbeatTimer = window.setInterval(() => {
    // 两个心跳周期无 pong：连接视为半开，主动关闭触发重连
    if (Date.now() - lastPongAt > PONG_TIMEOUT) {
      ws?.close()
      return
    }
    send('ping', {})
  }, HEARTBEAT_INTERVAL)
}

function stopHeartbeat() {
  if (heartbeatTimer) {
    clearInterval(heartbeatTimer)
    heartbeatTimer = null
  }
}

function closeSocket() {
  if (!ws) return
  ws.onopen = null
  ws.onmessage = null
  ws.onclose = null
  ws.onerror = null
  ws.close()
  ws = null
}

function rejectAllPending(reason: string) {
  for (const [clientMsgId, pending] of pendingAcks) {
    clearTimeout(pending.timer)
    pending.reject(reason)
    pendingAcks.delete(clientMsgId)
  }
}

export function useChatSocket() {
  /** 建立连接（幂等）：已连接/连接中只更新回调 */
  function connect(h: ChatWsHandlers) {
    handlers = h
    closedByUser = false
    if (ws) return
    doConnect()
  }

  /** 主动断开（组件卸载/登出）：不再重连，拒绝所有待 ACK */
  function disconnect() {
    closedByUser = true
    stopHeartbeat()
    if (reconnectTimer) {
      clearTimeout(reconnectTimer)
      reconnectTimer = null
    }
    rejectAllPending('disconnected')
    closeSocket()
    connected.value = false
  }

  function waitAck(clientMsgId: string, timeout: number): Promise<void> {
    return new Promise((resolve, reject) => {
      const timer = window.setTimeout(() => {
        pendingAcks.delete(clientMsgId)
        reject('ack timeout')
      }, timeout)
      pendingAcks.set(clientMsgId, { resolve, reject, timer })
    })
  }

  return { connected, connect, disconnect, send, waitAck, isOpen }
}