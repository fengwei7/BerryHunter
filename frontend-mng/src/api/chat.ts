import http, { unwrap } from './http'
import type {
  AdminGrantDTO,
  ChannelCreateDTO,
  ChannelSearchVO,
  ChatUserVO,
  ConversationUpdateDTO,
  ConversationVO,
  GroupCreateDTO,
  MemberAddDTO,
  MemberVO,
  MessageVO,
  OnlineMemberListVO,
  ReadReportDTO,
  RecallDTO,
  SendMessageDTO,
  SingleConversationDTO,
} from './types'

// ---------- Conversation ----------

export function createSingleConversation(dto: SingleConversationDTO): Promise<ConversationVO> {
  return unwrap<ConversationVO>(http.post('/chat/conversation/single', dto))
}

export function createGroupConversation(dto: GroupCreateDTO): Promise<ConversationVO> {
  return unwrap<ConversationVO>(http.post('/chat/conversation/group', dto))
}

export function createChannelConversation(dto: ChannelCreateDTO): Promise<ConversationVO> {
  return unwrap<ConversationVO>(http.post('/chat/conversation/channel', dto))
}

export function listMyConversations(): Promise<ConversationVO[]> {
  return unwrap<ConversationVO[]>(http.get('/chat/conversation'))
}

export function updateConversation(
  code: string,
  dto: ConversationUpdateDTO,
): Promise<ConversationVO> {
  return unwrap<ConversationVO>(http.put(`/chat/conversation/${code}`, dto))
}

export function dissolveConversation(code: string): Promise<void> {
  return unwrap<void>(http.delete(`/chat/conversation/${code}`))
}

export function quitConversation(code: string): Promise<void> {
  return unwrap<void>(http.post(`/chat/conversation/${code}/quit`))
}

export function subscribeChannel(code: string, inviteCode?: string): Promise<ConversationVO> {
  return unwrap<ConversationVO>(
    http.post(`/chat/conversation/${code}/subscribe`, null, { params: { inviteCode } }),
  )
}

// ---------- Member ----------

export function listMembers(conversationCode: string): Promise<MemberVO[]> {
  return unwrap<MemberVO[]>(http.get(`/chat/conversation/${conversationCode}/members`))
}

export function addMembers(conversationCode: string, dto: MemberAddDTO): Promise<void> {
  return unwrap<void>(http.post(`/chat/conversation/${conversationCode}/members`, dto))
}

export function kickMember(conversationCode: string, userCode: string): Promise<void> {
  return unwrap<void>(http.delete(`/chat/conversation/${conversationCode}/members/${userCode}`))
}

export function setAdmin(conversationCode: string, dto: AdminGrantDTO): Promise<void> {
  return unwrap<void>(http.put(`/chat/conversation/${conversationCode}/admin`, dto))
}

// ---------- Message ----------

export function sendMessage(dto: SendMessageDTO): Promise<MessageVO> {
  return unwrap<MessageVO>(http.post('/chat/message', dto))
}

export function listMessages(
  conversationCode: string,
  params: { beforeSeq?: number; afterSeq?: number; limit?: number },
): Promise<MessageVO[]> {
  return unwrap<MessageVO[]>(
    http.get(`/chat/conversation/${conversationCode}/messages`, { params }),
  )
}

export function recallMessage(conversationCode: string, dto: RecallDTO): Promise<void> {
  return unwrap<void>(http.post(`/chat/conversation/${conversationCode}/recall`, dto))
}

export function listRecalledMessages(conversationCode: string, since?: string): Promise<string[]> {
  return unwrap<string[]>(
    http.get(`/chat/conversation/${conversationCode}/recalled`, { params: { since } }),
  )
}

export function reportRead(conversationCode: string, dto: ReadReportDTO): Promise<void> {
  return unwrap<void>(http.post(`/chat/conversation/${conversationCode}/read`, dto))
}

// ---------- Search ----------

export function searchUsers(keyword?: string): Promise<ChatUserVO[]> {
  return unwrap<ChatUserVO[]>(http.get('/chat/user/search', { params: { keyword } }))
}

export function searchChannels(keyword?: string): Promise<ChannelSearchVO[]> {
  return unwrap<ChannelSearchVO[]>(http.get('/chat/channel/search', { params: { keyword } }))
}

/** 搜索历史消息 */
export function searchMessages(
  conversationCode: string,
  keyword: string,
  limit?: number,
): Promise<MessageVO[]> {
  return unwrap<MessageVO[]>(
    http.get(`/chat/conversation/${conversationCode}/messages/search`, {
      params: { keyword, limit },
    }),
  )
}

/** 查询会话在线成员（含统计） */
export function listOnlineMembers(conversationCode: string): Promise<OnlineMemberListVO> {
  return unwrap<OnlineMemberListVO>(http.get(`/chat/conversation/${conversationCode}/online`))
}
