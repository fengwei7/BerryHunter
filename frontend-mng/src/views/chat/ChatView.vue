<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import type { FormInst, UploadFileInfo } from 'naive-ui'
import {
  NAvatar,
  NBadge,
  NButton,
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
  NUpload,
  useMessage,
} from 'naive-ui'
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
import type {
  ChannelSearchVO,
  ChatUserVO,
  ConversationVO,
  ImageMessageContent,
  MemberVO,
  MessageVO,
  OnlineMemberListVO,
} from '@/api/types'
import { useAuthStore } from '@/stores/auth'
import { useChatStore } from '@/stores/chat'

const auth = useAuthStore()
const chat = useChatStore()
const message = useMessage()

const messageListRef = ref<HTMLDivElement | null>(null)
const inputText = ref('')

const isOwner = computed(() => chat.current?.myRole === 2)
const isAdmin = computed(() => chat.current?.myRole === 1 || chat.current?.myRole === 2)

// ==================== 消息区 ====================

function scrollToBottom() {
  nextTick(() => {
    const el = messageListRef.value
    if (el) el.scrollTop = el.scrollHeight
  })
}

// 新消息/重连补拉达到时滚动到底部
watch(() => chat.incomingTick, scrollToBottom)

async function selectConv(conv: ConversationVO) {
  await chat.selectConversation(conv)
  scrollToBottom()
}

async function handleLoadMore() {
  const el = messageListRef.value
  const prevHeight = el?.scrollHeight ?? 0
  await chat.loadMore()
  await nextTick()
  // 前插历史消息后恢复视觉位置，避免视图跳到最旧消息
  if (el) el.scrollTop += el.scrollHeight - prevHeight
}

async function handleSend() {
  if (await chat.sendText(inputText.value)) {
    inputText.value = ''
  }
}

async function handleImageUpload({ file }: { file: UploadFileInfo }) {
  if (file.file) await chat.sendImage(file.file)
}

async function handleRecall(msg: MessageVO) {
  try {
    await chatApi.recallMessage(msg.conversationCode, { messageCode: msg.code })
    chat.handleRecalled(msg.conversationCode, msg.code)
    message.success('已撤回')
  } catch {
    // 拦截器已提示
  }
}

async function handleDissolve() {
  await chat.dissolveCurrent()
}

async function handleQuit() {
  await chat.quitCurrent()
}

// ==================== 展示辅助 ====================

function pad(n: number): string {
  return n.toString().padStart(2, '0')
}

/** 今天显示 HH:mm；同年显示 MM-DD HH:mm；跨年显示 YYYY-MM-DD */
function formatTime(time: string): string {
  const d = new Date(time)
  const now = new Date()
  const hm = `${pad(d.getHours())}:${pad(d.getMinutes())}`
  if (d.toDateString() === now.toDateString()) return hm
  const md = `${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
  return d.getFullYear() === now.getFullYear() ? `${md} ${hm}` : `${d.getFullYear()}-${md}`
}

function parseImageContent(content: string | null): ImageMessageContent | null {
  if (!content) return null
  try {
    return JSON.parse(content) as ImageMessageContent
  } catch {
    return null
  }
}

function previewText(conv: ConversationVO): string {
  const last = conv.lastMessage
  if (!last) return '暂无消息'
  if (last.status === 1) return '[已撤回]'
  if (last.contentType === 2) return '[图片]'
  return last.content || '暂无消息'
}

// ==================== 成员管理 ====================

const memberDrawerVisible = ref(false)
const members = ref<MemberVO[]>([])
const memberLoading = ref(false)
const onlineStat = ref<{ total: number; onlineCount: number }>({ total: 0, onlineCount: 0 })

async function openMembers() {
  if (!chat.current) return
  memberDrawerVisible.value = true
  memberLoading.value = true
  try {
    const result: OnlineMemberListVO = await chatApi.listOnlineMembers(chat.current.code)
    members.value = result.members
    onlineStat.value = { total: result.total, onlineCount: result.onlineCount }
  } catch {
    // 拦截器已提示
  } finally {
    memberLoading.value = false
  }
}

async function handleKick(userCode: string) {
  if (!chat.current) return
  try {
    await chatApi.kickMember(chat.current.code, userCode)
    message.success('已移除')
    members.value = members.value.filter((m) => m.userCode !== userCode)
  } catch {
    // 拦截器已提示
  }
}

async function handleGrantAdmin(userCode: string, grant: boolean) {
  if (!chat.current) return
  try {
    await chatApi.setAdmin(chat.current.code, { userCode, grant })
    message.success(grant ? '已设为管理员' : '已撤销管理员')
    const m = members.value.find((x) => x.userCode === userCode)
    if (m) m.role = grant ? 1 : 0
  } catch {
    // 拦截器已提示
  }
}

// ==================== 添加成员 ====================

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
  if (!chat.current || selectedUserCodes.value.length === 0) return
  try {
    await chatApi.addMembers(chat.current.code, { userCodes: selectedUserCodes.value })
    message.success('成员已添加')
    addMemberVisible.value = false
    selectedUserCodes.value = []
    searchUserResults.value = []
    searchUserKeyword.value = ''
  } catch {
    // 拦截器已提示
  }
}

// ==================== 创建会话 ====================

const createModalVisible = ref(false)
const createTab = ref('single')
const createLoading = ref(false)
const createFormRef = ref<FormInst | null>(null)

const singleForm = reactive({ targetUserCode: '' })
const groupForm = reactive({ name: '' })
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
      conv = await chatApi.createSingleConversation({
        targetUserCode: singleForm.targetUserCode.trim(),
      })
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
    await chat.addConversation(conv)
    scrollToBottom()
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
  channelForm.name = ''
  channelForm.description = ''
  groupSearchKeyword.value = ''
  groupSearchResults.value = []
  selectedGroupMembers.value = []
}

// ==================== 消息搜索 ====================

const msgSearchVisible = ref(false)
const msgSearchKeyword = ref('')
const msgSearchLoading = ref(false)
const msgSearchResults = ref<MessageVO[]>([])

async function handleSearchMessages() {
  if (!chat.current || !msgSearchKeyword.value.trim()) return
  msgSearchLoading.value = true
  try {
    msgSearchResults.value = await chatApi.searchMessages(
      chat.current.code,
      msgSearchKeyword.value.trim(),
      50,
    )
  } catch {
    // 拦截器已提示
  } finally {
    msgSearchLoading.value = false
  }
}

function jumpToMessage(msg: MessageVO) {
  msgSearchVisible.value = false
  // 如果消息在当前内存列表中，不需要额外操作；
  // 否则可以扩展为增量拉取该消息附近的上下文
  const idx = chat.messages.findIndex((m) => m.code === msg.code)
  if (idx >= 0) {
    // 简单滚动到该消息位置（通过 DOM 查询）
    nextTick(() => {
      const el = document.querySelector(`[data-msg-code="${msg.code}"]`)
      el?.scrollIntoView({ behavior: 'smooth', block: 'center' })
    })
  }
}

// ==================== 频道发现 ====================

const channelSearchVisible = ref(false)
const channelSearchKeyword = ref('')
const channelSearchLoading = ref(false)
const channelSearchResults = ref<ChannelSearchVO[]>([])

async function searchChannel() {
  channelSearchLoading.value = true
  try {
    channelSearchResults.value = await chatApi.searchChannels(
      channelSearchKeyword.value || undefined,
    )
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
    await chat.addConversation(conv)
    scrollToBottom()
    message.success('订阅成功')
  } catch {
    // 拦截器已提示
  }
}

// ==================== 生命周期 ====================

onMounted(() => chat.init())
onUnmounted(() => chat.dispose())
</script>

<template>
  <div class="chat-layout">
    <!-- 会话列表 -->
    <div class="chat-sidebar">
      <div class="chat-sidebar-header">
        <span class="chat-title">消息</span>
        <n-space :size="4">
          <n-button quaternary circle size="small" @click="channelSearchVisible = true">
            <template #icon
              ><n-icon><SearchOutline /></n-icon
            ></template>
          </n-button>
          <n-button quaternary circle size="small" @click="createModalVisible = true">
            <template #icon
              ><n-icon><AddOutline /></n-icon
            ></template>
          </n-button>
          <n-button quaternary circle size="small" @click="chat.loadConversations">
            <template #icon
              ><n-icon><RefreshOutline /></n-icon
            ></template>
          </n-button>
        </n-space>
      </div>
      <div class="conv-list">
        <n-empty
          v-if="!chat.conversations.length"
          description="暂无会话"
          style="padding-top: 40px"
        />
        <div
          v-for="conv in chat.conversations"
          :key="conv.code"
          class="conv-item"
          :class="{ active: chat.current?.code === conv.code }"
          @click="selectConv(conv)"
        >
          <n-badge :value="conv.unreadCount || 0" :max="99" :show="!!conv.unreadCount">
            <n-avatar round size="small" :src="chat.convAvatar(conv)">
              {{ chat.convDisplayName(conv).slice(0, 1) }}
            </n-avatar>
          </n-badge>
          <div class="conv-info">
            <div class="conv-name-row">
              <n-ellipsis class="conv-name">{{ chat.convDisplayName(conv) }}</n-ellipsis>
              <span v-if="conv.lastMessage" class="conv-time">{{
                formatTime(conv.lastMessage.createTime)
              }}</span>
            </div>
            <n-ellipsis class="conv-preview">{{ previewText(conv) }}</n-ellipsis>
          </div>
        </div>
      </div>
    </div>

    <!-- 消息区域 -->
    <div v-if="chat.current" class="chat-main">
      <!-- 头部 -->
      <div class="chat-header">
        <n-space align="center">
          <n-avatar round size="small" :src="chat.convAvatar(chat.current)">
            {{ chat.convDisplayName(chat.current).slice(0, 1) }}
          </n-avatar>
          <span class="chat-header-name">{{ chat.convDisplayName(chat.current) }}</span>
          <n-tag v-if="chat.current.type === 1" size="small" :bordered="false">单聊</n-tag>
          <n-tag v-else-if="chat.current.type === 2" size="small" type="success" :bordered="false"
            >群聊</n-tag
          >
          <n-tag v-else size="small" type="warning" :bordered="false">频道</n-tag>
          <n-tag v-if="!chat.connected" size="small" type="error" :bordered="false">断开</n-tag>
        </n-space>
        <n-space :size="8">
          <n-button quaternary size="small" @click="msgSearchVisible = true">
            <template #icon
              ><n-icon><SearchOutline /></n-icon
            ></template>
            搜索
          </n-button>
          <n-button v-if="chat.current.type !== 1" quaternary size="small" @click="openMembers">
            <template #icon
              ><n-icon><PeopleOutline /></n-icon
            ></template>
            成员
          </n-button>
          <n-popconfirm v-if="isOwner" @positive-click="handleDissolve">
            <template #trigger>
              <n-button quaternary size="small" type="error">
                <template #icon
                  ><n-icon><TrashOutline /></n-icon
                ></template>
                解散
              </n-button>
            </template>
            确定解散该会话吗？
          </n-popconfirm>
          <n-popconfirm v-else @positive-click="handleQuit">
            <template #trigger>
              <n-button quaternary size="small">
                <template #icon
                  ><n-icon><ExitOutline /></n-icon
                ></template>
                退出
              </n-button>
            </template>
            确定退出该会话吗？
          </n-popconfirm>
        </n-space>
      </div>

      <!-- 消息列表 -->
      <div ref="messageListRef" class="message-list">
        <div v-if="chat.hasMore" class="load-more">
          <n-button text size="small" :loading="chat.msgLoading" @click="handleLoadMore"
            >加载更多</n-button
          >
        </div>
        <template v-for="msg in chat.messages" :key="msg.code">
          <!-- 系统提示：居中文本，不渲染头像/气泡 -->
          <div v-if="msg.contentType === 3" class="tip-message">{{ msg.content }}</div>
          <div
            v-else
            class="message-item"
            :class="{ self: chat.isSelf(msg) }"
            :data-msg-code="msg.code"
          >
            <n-avatar
              v-if="!chat.isSelf(msg)"
              round
              size="small"
              :src="msg.senderAvatar || undefined"
            >
              {{ (msg.senderName || '?').slice(0, 1) }}
            </n-avatar>
            <div class="message-bubble-wrap">
              <div v-if="!chat.isSelf(msg)" class="message-sender">
                {{ msg.senderName || '未知' }}
              </div>
              <div
                class="message-bubble"
                :class="{ 'image-bubble': msg.contentType === 2 && msg.status !== 1 }"
              >
                <div v-if="msg.status === 1" class="recalled-text">消息已撤回</div>
                <n-image
                  v-else-if="msg.contentType === 2 && parseImageContent(msg.content)"
                  :src="parseImageContent(msg.content)!.url"
                  :preview-src="parseImageContent(msg.content)!.url"
                  class="message-image"
                />
                <span v-else>{{ msg.content }}</span>
              </div>
              <div class="message-meta">
                <n-button
                  v-if="chat.canRecall(msg)"
                  text
                  size="tiny"
                  type="primary"
                  @click="handleRecall(msg)"
                >
                  撤回
                </n-button>
                <span class="message-time">{{ formatTime(msg.createTime) }}</span>
              </div>
            </div>
            <n-avatar
              v-if="chat.isSelf(msg)"
              round
              size="small"
              :src="auth.user?.avatar || undefined"
            >
              {{ (auth.user?.nickname || auth.user?.username || '?').slice(0, 1) }}
            </n-avatar>
          </div>
        </template>
      </div>

      <!-- 输入区 -->
      <div class="chat-input-area">
        <n-space align="center" style="margin-bottom: 8px">
          <n-upload
            :show-file-list="false"
            accept="image/*"
            :default-upload="false"
            @before-upload="handleImageUpload"
          >
            <n-button text size="small">
              <template #icon
                ><n-icon><ChatbubbleOutline /></n-icon
              ></template>
              图片
            </n-button>
          </n-upload>
        </n-space>
        <n-input
          v-model:value="inputText"
          type="textarea"
          :rows="3"
          placeholder="输入消息，Enter 发送"
          @keyup.enter.prevent="handleSend"
        />
        <div class="chat-input-actions">
          <n-button type="primary" size="small" :loading="chat.sending" @click="handleSend">
            <template #icon
              ><n-icon><SendOutline /></n-icon
            ></template>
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
    <n-drawer-content :title="`成员 (${onlineStat.onlineCount}/${onlineStat.total} 在线)`" closable>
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
                <n-tag v-else-if="m.role === 1" size="tiny" type="warning" :bordered="false"
                  >管理员</n-tag
                >
                <n-tag v-if="m.online" size="tiny" type="success" :bordered="false">在线</n-tag>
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
                  <n-button text size="tiny" type="error" @click="handleKick(m.userCode)"
                    >移除</n-button
                  >
                </n-space>
              </template>
            </n-thing>
          </n-list-item>
        </n-list>
      </n-spin>
      <n-divider />
      <n-button v-if="isAdmin" block @click="addMemberVisible = true">
        <template #icon
          ><n-icon><PersonAddOutline /></n-icon
        ></template>
        添加成员
      </n-button>
    </n-drawer-content>
  </n-drawer>

  <!-- 添加成员 Modal -->
  <n-modal v-model:show="addMemberVisible" title="添加成员" preset="card" style="width: 420px">
    <n-input v-model:value="searchUserKeyword" placeholder="搜索用户" @keyup.enter="searchUsers">
      <template #suffix>
        <n-button text type="primary" :loading="searchUserLoading" @click="searchUsers"
          >搜索</n-button
        >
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
            :disabled="
              selectedUserCodes.includes(u.code) || members.some((m) => m.userCode === u.code)
            "
            @click="selectedUserCodes.push(u.code)"
          >
            {{
              members.some((m) => m.userCode === u.code)
                ? '已在群中'
                : selectedUserCodes.includes(u.code)
                  ? '已选'
                  : '选择'
            }}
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
            <n-input
              v-model:value="groupForm.name"
              placeholder="群名称"
              maxlength="50"
              show-count
            />
          </n-form-item>
          <n-form-item label="邀请成员">
            <n-input
              v-model:value="groupSearchKeyword"
              placeholder="搜索用户"
              @keyup.enter="searchForGroup"
            >
              <template #suffix>
                <n-button text type="primary" :loading="groupSearchLoading" @click="searchForGroup"
                  >搜索</n-button
                >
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
              <n-tag
                v-for="code in selectedGroupMembers"
                :key="code"
                closable
                @close="selectedGroupMembers = selectedGroupMembers.filter((c) => c !== code)"
              >
                {{ groupSearchResults.find((u) => u.code === code)?.nickname || code }}
              </n-tag>
            </n-space>
          </n-form-item>
        </n-form>
      </n-tab-pane>
      <n-tab-pane name="channel" tab="频道">
        <n-form :model="channelForm">
          <n-form-item label="频道名称" required>
            <n-input
              v-model:value="channelForm.name"
              placeholder="频道名称"
              maxlength="50"
              show-count
            />
          </n-form-item>
          <n-form-item label="简介">
            <n-input
              v-model:value="channelForm.description"
              type="textarea"
              :rows="2"
              placeholder="简介"
              maxlength="200"
              show-count
            />
          </n-form-item>
        </n-form>
      </n-tab-pane>
    </n-tabs>
    <n-space justify="end" style="margin-top: 16px">
      <n-button @click="createModalVisible = false">取消</n-button>
      <n-button type="primary" :loading="createLoading" @click="submitCreate">创建</n-button>
    </n-space>
  </n-modal>

  <!-- 消息搜索 Modal -->
  <n-modal
    v-model:show="msgSearchVisible"
    title="搜索历史消息"
    preset="card"
    style="width: 560px; max-width: calc(100vw - 32px)"
  >
    <n-input
      v-model:value="msgSearchKeyword"
      placeholder="输入关键词"
      clearable
      @keyup.enter="handleSearchMessages"
    >
      <template #suffix>
        <n-button text type="primary" :loading="msgSearchLoading" @click="handleSearchMessages"
          >搜索</n-button
        >
      </template>
    </n-input>
    <n-list style="margin-top: 12px; max-height: 400px; overflow-y: auto">
      <n-empty
        v-if="!msgSearchLoading && msgSearchResults.length === 0 && msgSearchKeyword"
        description="无结果"
      />
      <n-list-item
        v-for="msg in msgSearchResults"
        :key="msg.code"
        style="cursor: pointer"
        @click="jumpToMessage(msg)"
      >
        <n-space vertical :size="2">
          <n-space align="center" :size="8">
            <strong>{{ msg.senderName || msg.senderCode }}</strong>
            <n-text depth="3" style="font-size: 12px">{{ formatTime(msg.createTime) }}</n-text>
          </n-space>
          <n-text depth="2">{{ msg.content }}</n-text>
        </n-space>
      </n-list-item>
    </n-list>
  </n-modal>

  <!-- 频道搜索 Modal -->
  <n-modal v-model:show="channelSearchVisible" title="发现频道" preset="card" style="width: 480px">
    <n-input
      v-model:value="channelSearchKeyword"
      placeholder="搜索频道"
      @keyup.enter="searchChannel"
    >
      <template #suffix>
        <n-button text type="primary" :loading="channelSearchLoading" @click="searchChannel"
          >搜索</n-button
        >
      </template>
    </n-input>
    <n-list style="margin-top: 12px">
      <n-list-item v-for="ch in channelSearchResults" :key="ch.code">
        <n-space align="center" justify="space-between" style="width: 100%">
          <n-space vertical :size="2">
            <strong>{{ ch.name }}</strong>
            <n-text depth="3" style="font-size: 12px"
              >{{ ch.description || '暂无简介' }} · {{ ch.memberCount }} 人</n-text
            >
          </n-space>
          <n-button
            v-if="!ch.subscribed"
            type="primary"
            size="small"
            @click="subscribeChannelItem(ch.code)"
            >订阅</n-button
          >
          <n-tag v-else size="small" :bordered="false">已订阅</n-tag>
        </n-space>
      </n-list-item>
    </n-list>
  </n-modal>
</template>

<style scoped>
/* ===== 容器与模块边界 ===== */
.chat-layout {
  display: flex;
  height: calc(100vh - 88px);
  background: var(--n-color);
  border: 1px solid var(--n-divider-color);
  border-radius: 8px;
  overflow: hidden;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
}

.chat-sidebar {
  width: 280px;
  display: flex;
  flex-direction: column;
  border-right: 1px solid var(--n-divider-color);
  background: rgba(128, 128, 128, 0.03);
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
  border-left: 3px solid transparent;
}

.conv-item:hover {
  background-color: rgba(128, 128, 128, 0.06);
}

.conv-item.active {
  background-color: rgba(24, 160, 88, 0.08);
  border-left-color: #18a058;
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
  background: var(--n-color);
}

.chat-header-name {
  font-size: 15px;
  font-weight: 500;
}

/* ===== 消息区 ===== */
.message-list {
  flex: 1;
  overflow-y: auto;
  padding: 16px;
  display: flex;
  flex-direction: column;
  gap: 12px;
  background: rgba(128, 128, 128, 0.03);
}

.load-more {
  text-align: center;
  padding: 4px 0;
}

/* 系统提示：居中灰色文本，非气泡 */
.tip-message {
  align-self: center;
  max-width: 80%;
  padding: 4px 12px;
  border-radius: 12px;
  background: rgba(128, 128, 128, 0.1);
  color: var(--n-text-color-3);
  font-size: 12px;
  line-height: 1.5;
  text-align: center;
}

.message-item {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  max-width: 70%;
}

/* 自己的消息：靠右对齐；DOM 顺序为 [气泡, 头像] => 头像天然在气泡右侧 */
.message-item.self {
  align-self: flex-end;
}

.message-bubble-wrap {
  display: flex;
  flex-direction: column;
  gap: 2px;
  align-items: flex-start;
}

.message-item.self .message-bubble-wrap {
  align-items: flex-end;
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

.message-bubble.image-bubble {
  padding: 4px;
  background: transparent;
  border: 1px solid var(--n-divider-color);
}

.message-image {
  max-width: 200px;
  max-height: 200px;
  border-radius: 6px;
  display: block;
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
  margin-left: 0;
  margin-right: 4px;
}

.recalled-text {
  color: var(--n-text-color-3);
  font-size: 13px;
  font-style: italic;
}

/* ===== 输入区 ===== */
.chat-input-area {
  padding: 12px 16px;
  border-top: 1px solid var(--n-divider-color);
  background: var(--n-color);
}

.chat-input-actions {
  text-align: right;
  margin-top: 8px;
}

.chat-empty {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
}
</style>
