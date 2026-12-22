/** 后端统一响应结构 */
export interface Result<T> {
  code: number
  message: string
  data: T
  timestamp: number
}

/** MyBatis-Plus Page 序列化结构 */
export interface PageResult<T> {
  records: T[]
  total: number
  pages: number
  current: number
  size: number
}

export interface UserVO {
  code: string
  username: string
  nickname: string | null
  email: string | null
  phone: string | null
  avatar: string | null
  gender: number | null
  remark: string | null
  status: number
  /** 列表接口为批量填充；部分场景可能为 null，使用前需空值防御 */
  roles: string[] | null
  permissions: string[] | null
  createTime: string | null
  updateTime: string | null
}

export interface RoleVO {
  code: string
  name: string
  sort: number | null
  status: number
  remark: string | null
  permissions: string[]
  createTime: string | null
  updateTime: string | null
}

export interface PermissionVO {
  code: string
  name: string
  type: string
  parentCode: string | null
  sort: number | null
  status: number
  remark: string | null
  createTime: string | null
  updateTime: string | null
}

export interface LoginDTO {
  username: string
  password: string
}

export interface RegisterDTO {
  username: string
  password: string
  nickname?: string
  email?: string
  phone?: string
}

export interface UserDTO {
  nickname?: string | null
  email?: string | null
  phone?: string | null
  avatar?: string | null
  gender?: number | null
  remark?: string | null
  status?: number | null
}

export interface RoleDTO {
  code: string
  name: string
  sort?: number | null
  status?: number | null
  remark?: string | null
  permissionCodes?: string[]
}

export interface PermissionDTO {
  code: string
  name: string
  type: string
  parentCode?: string | null
  sort?: number | null
  status?: number | null
  remark?: string | null
}

export interface ChangePasswordDTO {
  oldPassword: string
  newPassword: string
}

export interface AssignRoleDTO {
  roleCodes: string[]
}

// ==================== File ====================

export interface FileVO {
  fileCode: string
  url: string
  width?: number
  height?: number
  size?: number
}

/** 管理后台文件列表项 */
export interface AdminFileVO {
  fileCode: string
  url: string
  width?: number
  height?: number
  size?: number
  originalName: string | null
  mimeType: string | null
  uploaderId: number | null
  createTime: string | null
}

// ==================== Chat ====================

export interface ChatUserVO {
  code: string
  username: string
  nickname: string | null
  avatar: string | null
}

export interface ConversationVO {
  code: string
  type: number
  name: string
  description: string | null
  ownerCode: string | null
  peer: ChatUserVO | null
  avatar: string | null
  lastSeq: number | null
  lastMessage: MessageVO | null
  unreadCount: number
  myRole: number
  memberCount: number
  updateTime: string | null
}

export interface MessageVO {
  code: string
  conversationCode: string
  seq: number
  senderCode: string
  senderName: string | null
  senderAvatar: string | null
  clientMsgId: string
  contentType: number
  content: string | null
  status: number
  recallTime: string | null
  createTime: string
}

export interface MemberVO {
  userCode: string
  username: string
  nickname: string | null
  avatar: string | null
  role: number
  lastReadSeq: number | null
  /** 是否在线 */
  online?: boolean
}

export interface OnlineMemberListVO {
  members: MemberVO[]
  total: number
  onlineCount: number
}

export interface ChannelSearchVO {
  code: string
  name: string
  description: string | null
  memberCount: number
  subscribed: boolean
}

export interface ImageMessageContent {
  fileCode: string
  url?: string
  width?: number
  height?: number
  size?: number
}

// DTO

export interface SendMessageDTO {
  conversationCode: string
  clientMsgId: string
  contentType: number
  content: string
}

export interface SingleConversationDTO {
  targetUserCode: string
}

export interface GroupCreateDTO {
  name: string
  memberCodes?: string[]
}

export interface ChannelCreateDTO {
  name: string
  description?: string
}

export interface ConversationUpdateDTO {
  name?: string
  description?: string
}

export interface MemberAddDTO {
  userCodes: string[]
}

export interface AdminGrantDTO {
  userCode: string
  grant: boolean
}

export interface RecallDTO {
  messageCode: string
}

export interface ReadReportDTO {
  readSeq: number
}