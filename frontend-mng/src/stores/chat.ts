import { ref } from 'vue'
import { defineStore } from 'pinia'
import { createDiscreteApi } from 'naive-ui'
import router from '@/router'
import * as chatApi from '@/api/chat'
import { uploadFile } from '@/api/file'
import type { ConversationVO, ImageMessageContent, MessageVO } from '@/api/types'
import { useAuthStore } from '@/stores/auth'
import { useChatSocket } from '@/composables/useChatSocket'

/** 内存中保留的消息条数上限：配合模板 v-memo 做窗口化渲染，控制长会话 DOM 规模 */
const MAX_KEPT_MESSAGES = 200
/** 本人撤回窗口（与后端一致：2 分钟） */
const RECALL_WINDOW_MS = 2 * 60 * 1000
/** 撤回窗口倒计时刷新间隔 */
const RECALL_TICK_MS = 10_000

const { message: discreteMessage } = createDiscreteApi(['message'])

/**
 * 聊天业务 Store：会话/消息状态 + 发送链路 + WS 帧处理 + 重连补偿。
 * 传输层细节（重连/心跳/ACK）见 composables/useChatSocket.ts。
 */
export const useChatStore = defineStore('chat', () => {
  const auth = useAuthStore()
  const socket = useChatSocket()

  const conversations = ref<ConversationVO[]>([])
  const current = ref<ConversationVO | null>(null)
  const messages = ref<MessageVO[]>([])
  const msgLoading = ref(false)
  const hasMore = ref(false)
  const sending = ref(false)
  /** 撤回窗口倒计时驱动：定期刷新使 canRecall 自动失效 */
  const nowTick = ref(Date.now())
  /** 新消息到达信号：视图 watch 后滚动到底部 */
  const incomingTick = ref(0)

  const connected = socket.connected

  let recallTicker: number | null = null
  let loadReqId = 0
  let lastSyncAt: string | null = null
  let inited = false

  // ==================== UI 辅助 ====================

  function isSelf(msg: MessageVO): boolean {
    return msg.senderCode === auth.user?.code
  }

  /** 是否展示撤回按钮：本人 + 未撤回 + 非 tip + 仍在 2 分钟窗口内（nowTick 驱动动态隐藏） */
  function canRecall(msg: MessageVO): boolean {
    return (
      isSelf(msg) &&
      msg.status !== 1 &&
      msg.contentType !== 3 &&
      nowTick.value - new Date(msg.createTime).getTime() < RECALL_WINDOW_MS
    )
  }

  function convDisplayName(conv: ConversationVO): string {
    if (conv.type === 1 && conv.peer) {
      return conv.peer.nickname || conv.peer.username
    }
    return conv.name
  }

  function convAvatar(conv: ConversationVO): string | undefined {
    if (conv.type === 1 && conv.peer) {
      return conv.peer.avatar || undefined
    }
    return conv.avatar || undefined
  }

  // ==================== 消息合并 ====================

  /** 按 code 幂等合并（WS 广播与 HTTP 兜底/补拉可能重复投递同一条） */
  function upsertMessage(msg: MessageVO) {
    const idx = messages.value.findIndex((m) => m.code === msg.code)
    if (idx >= 0) {
      messages.value[idx] = msg
      return
    }
    messages.value.push(msg)
    // 窗口化：超出上限丢弃最早消息（继续上翻可重新拉取）
    if (messages.value.length > MAX_KEPT_MESSAGES) {
      messages.value.splice(0, messages.value.length - MAX_KEPT_MESSAGES)
    }
  }

  function markLastSync() {
    lastSyncAt = new Date().toISOString().slice(0, 19)
  }

  // ==================== 已读 ====================

  let lastReportedSeq = 0
  let lastReportedConv = ''

  function reportRead(convCode: string, seq: number) {
    if (lastReportedConv === convCode && lastReportedSeq >= seq) return
    lastReportedConv = convCode
    lastReportedSeq = seq
    if (socket.isOpen()) {
      socket.send('read', { conversationCode: convCode, readSeq: seq })
    } else {
      chatApi.reportRead(convCode, { readSeq: seq }).catch(() => {})
    }
  }

  // ==================== 会话/消息加载 ====================

  async function loadConversations() {
    try {
      conversations.value = await chatApi.listMyConversations()
    } catch {
      // 拦截器已提示
    }
  }

  async function selectConversation(conv: ConversationVO) {
    current.value = conv
    messages.value = []
    hasMore.value = true
    lastReportedConv = ''
    lastReportedSeq = 0
    conv.unreadCount = 0
    await loadMessages()
  }

  async function loadMessages(before?: number) {
    const conv = current.value
    if (!conv) return
    const code = conv.code
    const reqId = ++loadReqId
    msgLoading.value = true
    try {
      const list = await chatApi.listMessages(code, { beforeSeq: before, limit: 30 })
      // 会话已切换或已发起新请求：丢弃过期响应
      if (reqId !== loadReqId || current.value?.code !== code) return
      if (before) {
        messages.value = [...list, ...messages.value]
      } else {
        messages.value = list
      }
      hasMore.value = list.length === 30
      if (!before) {
        const last = list[list.length - 1]
        if (last) reportRead(code, last.seq)
      }
      markLastSync()
    } catch {
      // 拦截器已提示
    } finally {
      if (reqId === loadReqId) msgLoading.value = false
    }
  }

  async function loadMore() {
    if (!messages.value.length || !hasMore.value) return
    await loadMessages(messages.value[0]!.seq)
  }

  /** 新建/订阅成功后并入列表并选中（按 code 去重，避免重复项） */
  async function addConversation(conv: ConversationVO) {
    conversations.value = [conv, ...conversations.value.filter((c) => c.code !== conv.code)]
    await selectConversation(conv)
  }

  // ==================== 发送 ====================

  async function sendText(text: string): Promise<boolean> {
    const conv = current.value
    const content = text.trim()
    if (!content || !conv) return false
    const clientMsgId = crypto.randomUUID()
    const dto = { conversationCode: conv.code, clientMsgId, contentType: 1, content }
    sending.value = true
    try {
      if (!socket.isOpen()) {
        // WS 未连接：直接 HTTP，不做无意义的 ACK 空等
        handleNewMessage(await chatApi.sendMessage(dto))
      } else {
        socket.send('msg.send', dto)
        try {
          await socket.waitAck(clientMsgId, 5000)
        } catch (err) {
          // 仅 ACK 超时才兜底重发（clientMsgId 幂等）；业务错误直接抛出
          if (err === 'ack timeout') {
            handleNewMessage(await chatApi.sendMessage(dto))
          } else {
            throw err
          }
        }
      }
      return true
    } catch (err) {
      discreteMessage.error(typeof err === 'string' ? err : '发送失败')
      return false
    } finally {
      sending.value = false
    }
  }

  async function sendImage(file: File): Promise<void> {
    const conv = current.value
    if (!conv) return
    const clientMsgId = crypto.randomUUID()
    try {
      const fileVo = await uploadFile(file)
      const content: ImageMessageContent = {
        fileCode: fileVo.fileCode,
        url: fileVo.url,
        width: fileVo.width,
        height: fileVo.height,
        size: fileVo.size,
      }
      const dto = {
        conversationCode: conv.code,
        clientMsgId,
        contentType: 2,
        content: JSON.stringify(content),
      }
      if (!socket.isOpen()) {
        handleNewMessage(await chatApi.sendMessage(dto))
      } else {
        socket.send('msg.send', dto)
        try {
          await socket.waitAck(clientMsgId, 8000)
        } catch (err) {
          // ACK 超时兜底（clientMsgId 幂等），避免文件已上传消息却丢失
          if (err === 'ack timeout') {
            handleNewMessage(await chatApi.sendMessage(dto))
          } else {
            throw err
          }
        }
      }
    } catch (err) {
      discreteMessage.error(typeof err === 'string' ? err : '图片发送失败')
    }
  }

  // ==================== WS 帧处理 ====================

  function handleNewMessage(msg: MessageVO) {
    if (current.value?.code === msg.conversationCode) {
      upsertMessage(msg)
      incomingTick.value++
      if (!isSelf(msg)) {
        reportRead(msg.conversationCode, msg.seq)
      }
    }
    const conv = conversations.value.find((c) => c.code === msg.conversationCode)
    if (conv) {
      conv.lastMessage = msg
      conv.lastSeq = msg.seq
      if (current.value?.code !== msg.conversationCode) {
        conv.unreadCount = (conv.unreadCount || 0) + 1
      }
      // 置顶
      conversations.value = [conv, ...conversations.value.filter((c) => c.code !== conv.code)]
    }
  }

  function handleRecalled(convCode: string, msgCode: string) {
    if (current.value?.code === convCode) {
      const m = messages.value.find((x) => x.code === msgCode)
      if (m) {
        m.status = 1 // 已撤回（后端 MessageStatus.RECALLED=1）
        m.content = null
      }
    }
    const conv = conversations.value.find((c) => c.code === convCode)
    if (conv?.lastMessage?.code === msgCode) {
      conv.lastMessage.status = 1
      conv.lastMessage.content = null
    }
  }

  function handleConvRemoved(code: string) {
    conversations.value = conversations.value.filter((c) => c.code !== code)
    if (current.value?.code === code) {
      current.value = null
      messages.value = []
    }
  }

  async function dissolveCurrent(): Promise<boolean> {
    const conv = current.value
    if (!conv) return false
    try {
      await chatApi.dissolveConversation(conv.code)
      handleConvRemoved(conv.code)
      discreteMessage.success('会话已解散')
      return true
    } catch {
      return false
    }
  }

  async function quitCurrent(): Promise<boolean> {
    const conv = current.value
    if (!conv) return false
    try {
      await chatApi.quitConversation(conv.code)
      handleConvRemoved(conv.code)
      discreteMessage.success('已退出会话')
      return true
    } catch {
      return false
    }
  }

  // ==================== 重连补偿 ====================

  /** 刷新会话列表 → 当前会话增量拉取漏收消息 → 撤回补偿 */
  async function syncAfterReconnect() {
    await loadConversations()
    const cur = current.value
    if (!cur) return
    const latest = conversations.value.find((c) => c.code === cur.code)
    if (!latest) {
      // 断线期间被踢/解散
      current.value = null
      messages.value = []
      return
    }
    current.value = latest
    const code = latest.code
    try {
      const afterSeq = messages.value.length ? messages.value[messages.value.length - 1]!.seq : 0
      const missed = await chatApi.listMessages(code, { afterSeq, limit: 100 })
      if (current.value?.code !== code) return
      missed.forEach(upsertMessage)
      if (missed.length) {
        messages.value.sort((a, b) => a.seq - b.seq)
        incomingTick.value++
      }
      if (lastSyncAt) {
        const recalledCodes = await chatApi.listRecalledMessages(code, lastSyncAt)
        if (current.value?.code !== code) return
        recalledCodes.forEach((c) => handleRecalled(code, c))
      }
      markLastSync()
      const last = messages.value[messages.value.length - 1]
      if (last) reportRead(code, last.seq)
    } catch {
      // 拦截器已提示
    }
  }

  // ==================== 生命周期 ====================

  function onKicked(reason: string) {
    discreteMessage.warning(`会话已失效：${reason}`)
    auth.clearSession()
    router.replace('/login')
  }

  /** 进入聊天页调用：加载会话列表 + 建立 WS + 启动撤回窗口倒计时 */
  function init() {
    if (inited) return
    inited = true
    socket.connect({
      onMessage: handleNewMessage,
      onRecalled: handleRecalled,
      onConvEvent: handleConvRemoved,
      onReadUpdate: () => {
        // 单聊对方已读回执：当前 UI 不展示具体已读标记，预留扩展点
      },
      onReconnected: syncAfterReconnect,
      onKicked,
    })
    recallTicker = window.setInterval(() => {
      nowTick.value = Date.now()
    }, RECALL_TICK_MS)
    loadConversations()
  }

  /** 离开聊天页调用：断开 WS、停止定时器（store 状态保留，重进页面秒开） */
  function dispose() {
    socket.disconnect()
    if (recallTicker) {
      clearInterval(recallTicker)
      recallTicker = null
    }
    inited = false
  }

  return {
    connected,
    conversations,
    current,
    messages,
    msgLoading,
    hasMore,
    sending,
    incomingTick,
    isSelf,
    canRecall,
    convDisplayName,
    convAvatar,
    loadConversations,
    selectConversation,
    loadMore,
    addConversation,
    sendText,
    sendImage,
    handleNewMessage,
    handleRecalled,
    handleConvRemoved,
    dissolveCurrent,
    quitCurrent,
    reportRead,
    init,
    dispose,
  }
})