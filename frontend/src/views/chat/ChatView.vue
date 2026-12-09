<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, reactive, ref } from 'vue'
import {
  NAvatar,
  NBadge,
  NButton,
  NCard,
  NDivider,
  NDrawer,
  NDrawerContent,
  NEllipsis,
  NEmpty,
  NForm,
  NFormItem,
  NIcon,
  NImage,
  NInput,
  NList,
  NListItem,
  NModal,
  NPopconfirm,
  NSpace,
  NSpin,
  NTabPane,
  NTabs,
  NTag,
  NThing,
  NTooltip,
  NUpload,
  useMessage,
} from 'naive-ui'
import type { FormInst, UploadFileInfo } from 'naive-ui'
import {
  AddOutline,
  ChatbubbleOutline,
  ExitOutline,
  PeopleOutline,
  PersonAddOutline,
  RefreshOutline,
  SearchOutline,
  SendOutline,
  TrashOutline,
} from '@vicons/ionicons5'
import * as chatApi from '@/api/chat'
import { uploadFile } from '@/api/file'
import type {
  ChannelSearchVO,
  ChatUserVO,
  ConversationVO,
  ImageMessageContent,
  MemberVO,
  MessageVO,
} from '@/api/types'
import { getToken } from '@/api/http'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const message = useMessage()

// ==================== WS ====================

let ws: WebSocket | null = null
const wsConnected = ref(false)
const pendingAcks = new Map<string, { resolve: () => void; reject: (reason: string) => void; timer: number }>()

function connectWs() {
  const token = getToken()
  if (!token) return
  const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
  ws = new WebSocket(`${protocol}//${window.location.host}/ws/chat?token=${token}`)

  ws.onopen = () => {
    wsConnected.value = true
    // 心跳
    startHeartbeat()
  }

  ws.onmessage = (event) => {
    const frame = JSON.parse(event.data) as { type: string; data: unknown }
    handleWsFrame(frame.type, frame.data)
  }

  ws.onclose = () => {
    wsConnected.value = false
    stopHeartbeat()
    // 3s 后重连
    setTimeout(() => {
      if (auth.isLoggedIn) connectWs()
    }, 3000)
  }

  ws.onerror = () => {
    wsConnected.value = false
  }
}

let heartbeatTimer: number | null = null
function startHeartbeat() {
  stopHeartbeat()
  heartbeatTimer = window.setInterval(() => {
    wsSend('ping', {})
  }, 30000)
}
function stopHeartbeat() {
  if (heartbeatTimer) {
    clearInterval(heartbeatTimer)
    heartbeatTimer = null
  }
}

function wsSend(type: string, data: unknown) {
  if (ws && ws.readyState === WebSocket.OPEN) {
    ws.send(JSON.stringify({ type, data }))
  }
}

function handleWsFrame(type: string, data: unknown) {
  switch (type) {
    case 'pong':
      break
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
    case 'msg.new': {
      const msg = data as MessageVO
      handleNewMessage(msg)
      break
    }
    case 'msg.recalled': {
      const recalled = data as { conversationCode: string; messageCode: string }
      handleRecalled(recalled.conversationCode, recalled.messageCode)
      break
    }
    case 'read.update': {
      const read = data as { conversationCode: string; userCode: string; readSeq: number }
      handleReadUpdate(read.conversationCode, read.userCode, read.readSeq)
      break
    }
    case 'conv.dissolved':
    case 'conv.removed': {
      const ev = data as { conversationCode: string }
      handleConvRemoved(ev.conversationCode)
      break
    }
    case 'kick': {
      const kick = data as { reason: string }
      message.warning(`会话回收：${kick.reason}`)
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

function handleNewMessage(msg: MessageVO) {
  // 更新消息列表
  if (currentConv.value?.code === msg.conversationCode) {
    messages.value.push(msg)
    scrollToBottom()
    // 自动已读
    if (msg.senderCode !== auth.user?.code) {
      reportRead(msg.conversationCode, msg.seq)
    }
  }
  // 更新会话列表
  const conv = conversations.value.find((c) => c.code === msg.conversationCode)
  if (conv) {
    conv.lastMessage = msg
    conv.lastSeq = msg.seq
    if (currentConv.value?.code !== msg.conversationCode) {
      conv.unreadCount = (conv.unreadCount || 0) + 1
    }
    // 置顶
    conversations.value = [conv, ...conversations.value.filter((c) => c.code !== conv.code)]
  }
}

function handleRecalled(convCode: string, msgCode: string) {
  if (currentConv.value?.code === convCode) {
    const m = messages.value.find((x) => x.code === msgCode)
    if (m) {
      m.status = 2 // 已撤回
      m.content = null
    }
  }
  const conv = conversations.value.find((c) => c.code === convCode)
  if (conv?.lastMessage?.code === msgCode) {
    conv.lastMessage.status = 2
    conv.lastMessage.content = null
  }
}

function handleReadUpdate(convCode: string, userCode: string, readSeq: number) {
  // 单聊时更新对方已读状态（简化：不展示具体已读标记）
  if (currentConv.value?.code === convCode) {
    // 可在此处更新 UI 上的已读标记
  }
}

function handleConvRemoved(code: string) {
  conversations.value = conversations.value.filter((c) => c.code !== code)
  if (currentConv.value?.code === code) {
    currentConv.value = null
    messages.value = []
  }
}

// ==================== Data ====================

const conversations = ref<ConversationVO[]>([])
const currentConv = ref<ConversationVO | null>(null)
const messages = ref<MessageVO[]>([])
const msgLoading = ref(false)
const hasMore = ref(false)
const messageListRef = ref<HTMLDivElement | null>(null)

const isOwner = computed(() => currentConv.value?.myRole === 2)
const isAdmin = computed(() => currentConv.value?.myRole === 1 || currentConv.value?.myRole === 2)

async function loadConversations() {
  try {
    conversations.value = await chatApi.listMyConversations()
  } catch {
    // 拦截器已提示
  }
}

async function dissolveConversation(code: string) {
  try {
    await chatApi.dissolveConversation(code)
    handleConvRemoved(code)
    message.success('会话已解散')
  } catch {
    // 拦截器已提示
  }
}

async function quitConversation(code: string) {
  try {
    await chatApi.quitConversation(code)
    handleConvRemoved(code)
    message.success('已退出会话')
  } catch {
    // 拦截器已提示
  }
}

async function selectConversation(conv: ConversationVO) {
  currentConv.value = conv
  messages.value = []
  hasMore.value = true
  conv.unreadCount = 0
  await loadMessages()
}

async function loadMessages(before?: number) {
  if (!currentConv.value) return
  msgLoading.value = true
  try {
    const list = await chatApi.listMessages(currentConv.value.code, {
      beforeSeq: before,
      limit: 30,
    })
    if (before) {
      messages.value = [...list, ...messages.value]
      hasMore.value = list.length === 30
    } else {
      messages.value = list
      hasMore.value = list.length === 30
      await nextTick()
      scrollToBottom()
      // 标记已读
      const last = list[list.length - 1]
      if (last) reportRead(currentConv.value.code, last.seq)
    }
  } catch {
    // 拦截器已提示
  } finally {
    msgLoading.value = false
  }
}

async function loadMore() {
  if (!messages.value.length || !hasMore.value) return
  const first = messages.value[0]!
  await loadMessages(first.seq)
}

function scrollToBottom() {
  nextTick(() => {
    const el = messageListRef.value
    if (el) el.scrollTop = el.scrollHeight
  })
}

function reportRead(convCode: string, seq: number) {
  chatApi.reportRead(convCode, { readSeq: seq }).catch(() => {})
  wsSend('read', { conversationCode: convCode, readSeq: seq })
}

// ==================== Send ====================

const inputText = ref('')
const sending = ref(false)

async function sendText() {
  const text = inputText.value.trim()
  if (!text || !currentConv.value) return
  const clientMsgId = crypto.randomUUID()
  const dto = {
    conversationCode: currentConv.value.code,
    clientMsgId,
    contentType: 1,
    content: text,
  }
  sending.value = true
  try {
    // 先 WS 发送，等 ack
    wsSend('msg.send', dto)
    await waitAck(clientMsgId, 5000)
    inputText.value = ''
  } catch (err) {
    // WS 失败用 HTTP 兜底
    try {
      const msg = await chatApi.sendMessage(dto)
      handleNewMessage(msg)
      inputText.value = ''
    } catch {
      message.error('发送失败')
    }
  } finally {
    sending.value = false
  }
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

async function sendImage(file: File) {
  if (!currentConv.value) return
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
      conversationCode: currentConv.value.code,
      clientMsgId,
      contentType: 2,
      content: JSON.stringify(content),
    }
    wsSend('msg.send', dto)
    await waitAck(clientMsgId, 8000)
  } catch {
    message.error('图片发送失败')
  }
}

async function handleImageUpload({ file }: { file: UploadFileInfo }) {
  if (file.file) await sendImage(file.file)
}

async function handleRecall(msg: MessageVO) {
  try {
    await chatApi.recallMessage(msg.conversationCode, { messageCode: msg.code })
    handleRecalled(msg.conversationCode, msg.code)
    message.success('已撤回')
  } catch {
    // 拦截器已提示
  }
}

// ==================== UI Helpers ====================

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

function isSelf(msg: MessageVO): boolean {
  return msg.senderCode === auth.user?.code
}

function formatTime(time: string): string {
  const d = new Date(time)
  return `${d.getHours().toString().padStart(2, '0')}:${d.getMinutes().toString().padStart(2, '0')}`
}

function parseImageContent(content: string | null): ImageMessageContent | null {
  if (!content) return null
  try {
    return JSON.parse(content) as ImageMessageContent
  } catch {
    return null
  }
}

// ==================== Members Drawer ====================

const memberDrawerVisible = ref(false)
const members = ref<MemberVO[]>([])
const memberLoading = ref(false)

async function openMembers() {
  if (!currentConv.value) return
  memberDrawerVisible.value = true
  memberLoading.value = true
  try {
    members.value = await chatApi.listMembers(currentConv.value.code)
  } catch {
    // 拦截器已提示
  } finally {
    memberLoading.value = false
  }
}

async function handleKick(userCode: string) {
  if (!currentConv.value) return
  try {
    await chatApi.kickMember(currentConv.value.code, userCode)
    message.success('已移除')
    members.value = members.value.filter((m) => m.userCode !== userCode)
  } catch {
    // 拦截器已提示
  }
}

async function handleGrantAdmin(userCode: string, grant: boolean) {
  if (!currentConv.value) return
  try {
    await chatApi.setAdmin(currentConv.value.code, { userCode, grant })
    message.success(grant ? '已设为管理员' : '已撤销管理员')
    const m = members.value.find((x) => x.userCode === userCode)
    if (m) m.role = grant ? 1 : 0
  } catch {
    // 拦截器已提示
  }
}

// ==================== Add Members Modal ====================

const addMemberVisible = ref(false)
const searchUserKeyword = ref('')
const searchUserLoading = ref(false)
const searchUserResults = ref<ChatUserVO[]>([])
const selectedUserCodes = ref<string[]>([])

async function searchUsers() {
  searchUserLoading.value = true
  try {
    searchUserResults.value = await chatApi.searchUsers(searchUserKeyword.value || undefined)
  } catch {
    // 拦截器已提示
  } finally {
    searchUserLoading.value = false
  }
}

async function submitAddMembers() {
  if (!currentConv.value || selectedUserCodes.value.length === 0) return
  try {
    await chatApi.addMembers(currentConv.value.code, { userCodes: selectedUserCodes.value })
    message.success('成员已添加')
    addMemberVisible.value = false
    selectedUserCodes.value = []
    searchUserResults.value = []
    searchUserKeyword.value = ''
  } catch {
    // 拦截器已提示
  }
}

// ==================== Create Conversation Modal ====================

const createModalVisible = ref(false)
const createTab = ref('single')
const createLoading = ref(false)
const createFormRef = ref<FormInst | null>(null)

const singleForm = reactive({ targetUserCode: '' })
const groupForm = reactive({ name: '', memberCodes: [] as string[] })
const channelForm = reactive({ name: '', description: '' })

const groupSearchKeyword = ref('')
const groupSearchResults = ref<ChatUserVO[]>([])
const groupSearchLoading = ref(false)
const selectedGroupMembers = ref<string[]>([])

async function searchForGroup() {
  groupSearchLoading.value = true
  try {
    groupSearchResults.value = await chatApi.searchUsers(groupSearchKeyword.value || undefined)
  } catch {
    // 拦截器已提示
  } finally {
    groupSearchLoading.value = false
  }
}

async function submitCreate() {
  if (createTab.value === 'group' && createFormRef.value) {
    try {
      await createFormRef.value.validate()
    } catch {
      return
    }
  }
  if (createTab.value === 'single' && !singleForm.targetUserCode.trim()) {
    message.error('请输入对方用户编码')
    return
  }
  if (createTab.value === 'channel' && !channelForm.name.trim()) {
    message.error('请输入频道名称')
    return
  }
  createLoading.value = true
  try {
    let conv: ConversationVO
    if (createTab.value === 'single') {
      conv = await chatApi.createSingleConversation({ targetUserCode: singleForm.targetUserCode.trim() })
    } else if (createTab.value === 'group') {
      conv = await chatApi.createGroupConversation({
        name: groupForm.name,
        memberCodes: selectedGroupMembers.value.length ? selectedGroupMembers.value : undefined,
      })
    } else {
      conv = await chatApi.createChannelConversation({
        name: channelForm.name,
        description: channelForm.description || undefined,
      })
    }
    createModalVisible.value = false
    resetCreateForm()
    conversations.value.unshift(conv)
    await selectConversation(conv)
    message.success('创建成功')
  } catch {
    // 拦截器已提示
  } finally {
    createLoading.value = false
  }
}

function resetCreateForm() {
  singleForm.targetUserCode = ''
  groupForm.name = ''
  groupForm.memberCodes = []
  channelForm.name = ''
  channelForm.description = ''
  groupSearchKeyword.value = ''
  groupSearchResults.value = []
  selectedGroupMembers.value = []
}

// ==================== Channel Search ====================

const channelSearchVisible = ref(false)
const channelSearchKeyword = ref('')
const channelSearchLoading = ref(false)
const channelSearchResults = ref<ChannelSearchVO[]>([])

async function searchChannel() {
  channelSearchLoading.value = true
  try {
    channelSearchResults.value = await chatApi.searchChannels(channelSearchKeyword.value || undefined)
  } catch {
    // 拦截器已提示
  } finally {
    channelSearchLoading.value = false
  }
}

async function subscribeChannelItem(code: string) {
  try {
    const conv = await chatApi.subscribeChannel(code)
    channelSearchVisible.value = false
    conversations.value.unshift(conv)
    await selectConversation(conv)
    message.success('订阅成功')
  } catch {
    // 拦截器已提示
  }
}

// ==================== Lifecycle ====================

onMounted(() => {
  loadConversations()
  connectWs()
})

onUnmounted(() => {
  stopHeartbeat()
  if (ws) {
    ws.close()
    ws = null
  }
})
</script>

<template>
  <div class="chat-layout">
    <!-- 会话列表 -->
    <div class="chat-sidebar">
      <div class="chat-sidebar-header">
        <span class="chat-title">消息</span>
        <n-space>
          <n-button quaternary circle size="small" @click="channelSearchVisible = true">
            <template #icon><n-icon><SearchOutline /></n-icon></template>
          </n-button>
          <n-button quaternary circle size="small" @click="createModalVisible = true">
            <template #icon><n-icon><AddOutline /></n-icon></template>
          </n-button>
          <n-button quaternary circle size="small" @click="loadConversations">
            <template #icon><n-icon><RefreshOutline /></n-icon></template>
          </n-button>
        </n-space>
      </div>
      <n-spin :show="false" class="conv-list">
        <n-empty v-if="!conversations.length" description="暂无会话" style="padding-top: 40px" />
        <div
          v-for="conv in conversations"
          :key="conv.code"
          class="conv-item"
          :class="{ active: currentConv?.code === conv.code }"
          @click="selectConversation(conv)"
        >
          <n-badge :value="conv.unreadCount || 0" :max="99" :show="!!conv.unreadCount">
            <n-avatar round size="small" :src="convAvatar(conv)">
              {{ convDisplayName(conv).slice(0, 1) }}
            </n-avatar>
          </n-badge>
          <div class="conv-info">
            <div class="conv-name-row">
              <n-ellipsis class="conv-name">{{ convDisplayName(conv) }}</n-ellipsis>
              <span v-if="conv.lastMessage" class="conv-time">{{ formatTime(conv.lastMessage.createTime) }}</span>
            </div>
            <n-ellipsis class="conv-preview">
              <span v-if="conv.lastMessage?.status === 2">[已撤回]</span>
              <span v-else-if="conv.lastMessage?.contentType === 2">[图片]</span>
              <span v-else>{{ conv.lastMessage?.content || '暂无消息' }}</span>
            </n-ellipsis>
          </div>
        </div>
      </n-spin>
    </div>

    <!-- 消息区域 -->
    <div v-if="currentConv" class="chat-main">
      <!-- 头部 -->
      <div class="chat-header">
        <n-space align="center">
          <n-avatar round size="small" :src="convAvatar(currentConv)">
            {{ convDisplayName(currentConv).slice(0, 1) }}
          </n-avatar>
          <span class="chat-header-name">{{ convDisplayName(currentConv) }}</span>
          <n-tag v-if="currentConv.type === 1" size="small" :bordered="false">单聊</n-tag>
          <n-tag v-else-if="currentConv.type === 2" size="small" type="success" :bordered="false">群聊</n-tag>
          <n-tag v-else size="small" type="warning" :bordered="false">频道</n-tag>
          <n-tag v-if="!wsConnected" size="small" type="error" :bordered="false">断开</n-tag>
        </n-space>
        <n-space>
          <n-button v-if="currentConv.type !== 1" quaternary size="small" @click="openMembers">
            <template #icon><n-icon><PeopleOutline /></n-icon></template>
            成员
          </n-button>
          <n-popconfirm v-if="isOwner" @positive-click="dissolveConversation(currentConv.code)">
            <template #trigger>
              <n-button quaternary size="small" type="error">
                <template #icon><n-icon><TrashOutline /></n-icon></template>
                解散
              </n-button>
            </template>
            确定解散该会话吗？
          </n-popconfirm>
          <n-popconfirm v-else @positive-click="quitConversation(currentConv.code)">
            <template #trigger>
              <n-button quaternary size="small">
                <template #icon><n-icon><ExitOutline /></n-icon></template>
                退出
              </n-button>
            </template>
            确定退出该会话吗？
          </n-popconfirm>
        </n-space>
      </div>

      <!-- 消息列表 -->
      <div ref="messageListRef" class="message-list">
        <div v-if="hasMore" class="load-more">
          <n-button text size="small" :loading="msgLoading" @click="loadMore">加载更多</n-button>
        </div>
        <div
          v-for="msg in messages"
          :key="msg.code"
          class="message-item"
          :class="{ self: isSelf(msg) }"
        >
          <n-avatar v-if="!isSelf(msg)" round size="small" :src="msg.senderAvatar || undefined">
            {{ (msg.senderName || '?').slice(0, 1) }}
          </n-avatar>
          <div class="message-bubble-wrap">
            <div v-if="!isSelf(msg)" class="message-sender">{{ msg.senderName || '未知' }}</div>
            <div class="message-bubble">
              <div v-if="msg.status === 2" class="recalled-text">消息已撤回</div>
              <n-image
                v-else-if="msg.contentType === 2 && parseImageContent(msg.content)"
                :src="parseImageContent(msg.content)!.url"
                :preview-src="parseImageContent(msg.content)!.url"
                style="max-width: 200px; max-height: 200px; border-radius: 6px"
              />
              <span v-else>{{ msg.content }}</span>
            </div>
            <div class="message-meta">
              <span class="message-time">{{ formatTime(msg.createTime) }}</span>
              <n-button
                v-if="isSelf(msg) && msg.status !== 2 && Date.now() - new Date(msg.createTime).getTime() < 120000"
                text
                size="tiny"
                type="primary"
                @click="handleRecall(msg)"
              >
                撤回
              </n-button>
            </div>
          </div>
          <n-avatar v-if="isSelf(msg)" round size="small" :src="auth.user?.avatar || undefined">
            {{ (auth.user?.nickname || auth.user?.username || '?').slice(0, 1) }}
          </n-avatar>
        </div>
      </div>

      <!-- 输入区 -->
      <div class="chat-input-area">
        <n-space align="center" style="margin-bottom: 8px">
          <n-upload :show-file-list="false" accept="image/*" @before-upload="handleImageUpload">
            <n-button text size="small">
              <template #icon><n-icon><ChatbubbleOutline /></n-icon></template>
              图片
            </n-button>
          </n-upload>
        </n-space>
        <n-input
          v-model:value="inputText"
          type="textarea"
          :rows="3"
          placeholder="输入消息..."
          @keyup.enter.prevent="sendText"
        />
        <div style="text-align: right; margin-top: 8px">
          <n-button type="primary" size="small" :loading="sending" @click="sendText">
            <template #icon><n-icon><SendOutline /></n-icon></template>
            发送
          </n-button>
        </div>
      </div>
    </div>

    <!-- 空状态 -->
    <div v-else class="chat-empty">
      <n-empty description="选择一个会话开始聊天" size="large" />
    </div>
  </div>

  <!-- 成员管理 Drawer -->
  <n-drawer v-model:show="memberDrawerVisible" :width="380" placement="right">
    <n-drawer-content :title="`成员 (${members.length})`" closable>
      <n-spin :show="memberLoading">
        <n-list>
          <n-list-item v-for="m in members" :key="m.userCode">
            <n-thing>
              <template #avatar>
                <n-avatar round size="small" :src="m.avatar || undefined">
                  {{ (m.nickname || m.username || '?').slice(0, 1) }}
                </n-avatar>
              </template>
              <template #header>
                {{ m.nickname || m.username }}
                <n-tag v-if="m.role === 2" size="tiny" type="error" :bordered="false">群主</n-tag>
                <n-tag v-else-if="m.role === 1" size="tiny" type="warning" :bordered="false">管理员</n-tag>
              </template>
              <template #description>{{ m.userCode }}</template>
              <template #action v-if="isOwner && m.userCode !== auth.user?.code">
                <n-space size="small">
                  <n-button
                    v-if="m.role === 0"
                    text
                    size="tiny"
                    type="primary"
                    @click="handleGrantAdmin(m.userCode, true)"
                  >
                    设管理员
                  </n-button>
                  <n-button
                    v-else-if="m.role === 1"
                    text
                    size="tiny"
                    @click="handleGrantAdmin(m.userCode, false)"
                  >
                    撤销管理
                  </n-button>
                  <n-button text size="tiny" type="error" @click="handleKick(m.userCode)">移除</n-button>
                </n-space>
              </template>
            </n-thing>
          </n-list-item>
        </n-list>
      </n-spin>
      <n-divider />
      <n-button v-if="isAdmin" block @click="addMemberVisible = true">
        <template #icon><n-icon><PersonAddOutline /></n-icon></template>
        添加成员
      </n-button>
    </n-drawer-content>
  </n-drawer>

  <!-- 添加成员 Modal -->
  <n-modal v-model:show="addMemberVisible" title="添加成员" preset="card" style="width: 420px">
    <n-input v-model:value="searchUserKeyword" placeholder="搜索用户" @keyup.enter="searchUsers">
      <template #suffix>
        <n-button text type="primary" :loading="searchUserLoading" @click="searchUsers">搜索</n-button>
      </template>
    </n-input>
    <n-list style="margin-top: 12px; max-height: 300px; overflow-y: auto">
      <n-list-item v-for="u in searchUserResults" :key="u.code">
        <n-space align="center" justify="space-between" style="width: 100%">
          <n-space align="center">
            <n-avatar round size="small" :src="u.avatar || undefined">
              {{ (u.nickname || u.username || '?').slice(0, 1) }}
            </n-avatar>
            <span>{{ u.nickname || u.username }}</span>
          </n-space>
          <n-button
            text
            type="primary"
            :disabled="selectedUserCodes.includes(u.code) || members.some((m) => m.userCode === u.code)"
            @click="selectedUserCodes.push(u.code)"
          >
            {{ members.some((m) => m.userCode === u.code) ? '已在群中' : (selectedUserCodes.includes(u.code) ? '已选' : '选择') }}
          </n-button>
        </n-space>
      </n-list-item>
    </n-list>
    <n-space justify="end" style="margin-top: 16px">
      <n-button @click="addMemberVisible = false">取消</n-button>
      <n-button type="primary" :disabled="!selectedUserCodes.length" @click="submitAddMembers">
        添加 ({{ selectedUserCodes.length }})
      </n-button>
    </n-space>
  </n-modal>

  <!-- 创建会话 Modal -->
  <n-modal v-model:show="createModalVisible" title="新建会话" preset="card" style="width: 480px">
    <n-tabs v-model:value="createTab" type="segment">
      <n-tab-pane name="single" tab="单聊">
        <n-form :model="singleForm">
          <n-form-item label="对方用户编码" required>
            <n-input v-model:value="singleForm.targetUserCode" placeholder="输入用户 code" />
          </n-form-item>
        </n-form>
      </n-tab-pane>
      <n-tab-pane name="group" tab="群聊">
        <n-form :model="groupForm" ref="createFormRef">
          <n-form-item label="群名称" required>
            <n-input v-model:value="groupForm.name" placeholder="群名称" maxlength="50" show-count />
          </n-form-item>
          <n-form-item label="邀请成员">
            <n-input v-model:value="groupSearchKeyword" placeholder="搜索用户" @keyup.enter="searchForGroup">
              <template #suffix>
                <n-button text type="primary" :loading="groupSearchLoading" @click="searchForGroup">搜索</n-button>
              </template>
            </n-input>
            <n-list style="margin-top: 8px; max-height: 200px; overflow-y: auto">
              <n-list-item v-for="u in groupSearchResults" :key="u.code">
                <n-space align="center" justify="space-between" style="width: 100%">
                  <n-space align="center">
                    <n-avatar round size="small" :src="u.avatar || undefined">
                      {{ (u.nickname || u.username || '?').slice(0, 1) }}
                    </n-avatar>
                    <span>{{ u.nickname || u.username }}</span>
                  </n-space>
                  <n-button
                    text
                    type="primary"
                    :disabled="selectedGroupMembers.includes(u.code)"
                    @click="selectedGroupMembers.push(u.code)"
                  >
                    {{ selectedGroupMembers.includes(u.code) ? '已选' : '选择' }}
                  </n-button>
                </n-space>
              </n-list-item>
            </n-list>
            <n-space v-if="selectedGroupMembers.length" size="small" style="margin-top: 8px">
              <n-tag v-for="code in selectedGroupMembers" :key="code" closable @close="selectedGroupMembers = selectedGroupMembers.filter((c) => c !== code)">
                {{ groupSearchResults.find((u) => u.code === code)?.nickname || code }}
              </n-tag>
            </n-space>
          </n-form-item>
        </n-form>
      </n-tab-pane>
      <n-tab-pane name="channel" tab="频道">
        <n-form :model="channelForm">
          <n-form-item label="频道名称" required>
            <n-input v-model:value="channelForm.name" placeholder="频道名称" maxlength="50" show-count />
          </n-form-item>
          <n-form-item label="简介">
            <n-input v-model:value="channelForm.description" type="textarea" :rows="2" placeholder="简介" maxlength="200" show-count />
          </n-form-item>
        </n-form>
      </n-tab-pane>
    </n-tabs>
    <n-space justify="end" style="margin-top: 16px">
      <n-button @click="createModalVisible = false">取消</n-button>
      <n-button type="primary" :loading="createLoading" @click="submitCreate">创建</n-button>
    </n-space>
  </n-modal>

  <!-- 频道搜索 Modal -->
  <n-modal v-model:show="channelSearchVisible" title="发现频道" preset="card" style="width: 480px">
    <n-input v-model:value="channelSearchKeyword" placeholder="搜索频道" @keyup.enter="searchChannel">
      <template #suffix>
        <n-button text type="primary" :loading="channelSearchLoading" @click="searchChannel">搜索</n-button>
      </template>
    </n-input>
    <n-list style="margin-top: 12px">
      <n-list-item v-for="ch in channelSearchResults" :key="ch.code">
        <n-space align="center" justify="space-between" style="width: 100%">
          <n-space vertical :size="2">
            <strong>{{ ch.name }}</strong>
            <n-text depth="3" style="font-size: 12px">{{ ch.description || '暂无简介' }} · {{ ch.memberCount }} 人</n-text>
          </n-space>
          <n-button v-if="!ch.subscribed" type="primary" size="small" @click="subscribeChannelItem(ch.code)">订阅</n-button>
          <n-tag v-else size="small" :bordered="false">已订阅</n-tag>
        </n-space>
      </n-list-item>
    </n-list>
  </n-modal>
</template>

<style scoped>
.chat-layout {
  display: flex;
  height: calc(100vh - 88px);
  background: var(--n-color);
  border-radius: 8px;
  overflow: hidden;
}

.chat-sidebar {
  width: 280px;
  border-right: 1px solid var(--n-divider-color);
  display: flex;
  flex-direction: column;
}

.chat-sidebar-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 16px;
  border-bottom: 1px solid var(--n-divider-color);
}

.chat-title {
  font-size: 16px;
  font-weight: 600;
}

.conv-list {
  flex: 1;
  overflow-y: auto;
}

.conv-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 16px;
  cursor: pointer;
  transition: background-color 0.15s;
}

.conv-item:hover {
  background-color: rgba(128, 128, 128, 0.06);
}

.conv-item.active {
  background-color: rgba(24, 160, 88, 0.08);
}

.conv-info {
  flex: 1;
  min-width: 0;
}

.conv-name-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.conv-name {
  font-size: 14px;
  font-weight: 500;
}

.conv-time {
  font-size: 11px;
  color: var(--n-text-color-3);
  white-space: nowrap;
}

.conv-preview {
  font-size: 12px;
  color: var(--n-text-color-3);
  margin-top: 2px;
}

.chat-main {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.chat-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 16px;
  border-bottom: 1px solid var(--n-divider-color);
}

.chat-header-name {
  font-size: 15px;
  font-weight: 500;
}

.message-list {
  flex: 1;
  overflow-y: auto;
  padding: 16px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.load-more {
  text-align: center;
  padding: 4px 0;
}

.message-item {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  max-width: 70%;
}

.message-item.self {
  align-self: flex-end;
  flex-direction: row-reverse;
}

.message-bubble-wrap {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.message-sender {
  font-size: 11px;
  color: var(--n-text-color-3);
  margin-left: 4px;
}

.message-bubble {
  background: var(--n-tag-color);
  padding: 8px 12px;
  border-radius: 8px;
  word-break: break-word;
  font-size: 14px;
  line-height: 1.5;
}

.message-item.self .message-bubble {
  background: #18a058;
  color: #fff;
}

.message-meta {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 11px;
  color: var(--n-text-color-3);
  margin-left: 4px;
}

.message-item.self .message-meta {
  justify-content: flex-end;
  margin-left: 0;
  margin-right: 4px;
}

.recalled-text {
  color: var(--n-text-color-3);
  font-size: 13px;
  font-style: italic;
}

.chat-input-area {
  padding: 12px 16px;
  border-top: 1px solid var(--n-divider-color);
}

.chat-empty {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
}
</style>
