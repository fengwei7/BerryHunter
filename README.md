# Fullstack App

Spring Boot + Vue 3 全栈单体应用：内置 RBAC 权限体系（用户/角色/权限）与完整的聊天 IM 模块（单聊 / 群聊 / 频道、文本 / 图片、撤回、已读回执、离线补拉）。

## 技术栈

| 层 | 技术 |
|---|---|
| 后端 | Java 8、Spring Boot 2.7.18、MyBatis-Plus 3.5.3.2、Sa-Token 1.39（鉴权）、MapStruct、Lombok、Log4j2、原生 WebSocket |
| 前端 | Vue 3.5 + TypeScript + Vite + Naive UI + Pinia + Vue Router + axios |
| 数据库 | SQLite（默认，开发）/ MySQL 8（可选），DDL 见 `db/` |

## 目录结构

```
backend/                  # Spring Boot 后端
  src/main/java/com/berry/backend/
    common/               # 基础能力：BaseEntity、Result、异常、缓存、常量、事件、CodeGenerator
    config/               # Sa-Token / MyBatis-Plus 插件 / WebSocket / CORS / 静态资源
    modules/system/       # 用户、角色、权限、登录注册、通用文件
    modules/chat/         # IM：会话、消息、成员、WS 网关、文件消息
  src/main/resources/     # application.yml（sqlite / mysql profile）
frontend/                 # Vue 3 前端（管理后台页面）
db/                       # 建表/初始化脚本
  init.cjs                # SQLite 初始化/迁移入口（重命名旧表 + 应用 schema）
  system_scheme.sql       # 系统表结构（SQLite，t_ 前缀）
  chat-schema.sql         # IM 表结构（SQLite，t_ 前缀）
  mysql_db_init.sql       # 全量建表脚本（MySQL 8）
http/                     # 接口冒烟与 E2E
  chat-test.http          # IDEA HTTP Client 冒烟脚本
  chat-e2e.mjs            # Node 全链路 E2E（HTTP + WebSocket）
```

## 快速开始

前置要求：JDK 8、Maven、Node.js ≥ 22（跑脚本/E2E 需要，前端工程见 `frontend/README.md`）。

```bash
# 1. 初始化/迁移 SQLite（首次或表结构变更后执行）
node --experimental-sqlite db/init.cjs

# 2. 启动后端（默认 8080，sqlite profile）
cd backend && mvn spring-boot:run

# 3. 启动前端（5173，/api 已代理到 8080）
cd frontend && npm install && npm run dev
```

切换 MySQL：修改 `application.yml` 的 `spring.profiles.active: mysql`，先执行 `db/mysql_db_init.sql` 建库建表。

## 架构约定

- **分层**：`controller → service(impl) → repository → mapper`，`entity / dto / vo / convert` 各司其职；同一模块的 `domain` 放充血模型（如有）。
- **表名统一 `t_` 前缀**：`t_sys_user`、`t_chat_conversation` 等，DDL 中唯一约束一律建表时内联。
- **对外只暴露 code，不暴露 id**：
  - 所有业务接口/WS 消息以 `code`（UUID）标识用户/角色/权限/会话/消息/文件；
  - 自增 `id`（标准雪花）仅用于表内关联，**任何 VO/DTO 不得携带内部 id**；
  - `PermissionVO` 的父级关系同样使用 `parentCode`。
- **枚举落库为整数**：`ConversationType`、`MessageContentType`、`MessageStatus`、`MemberRole`、`ConversationVisibility`、`SysStatus` 均实现 MP `IEnum<Integer>`，库值与旧常量完全兼容。
- **REST 前缀常量**：`ApiConstants.API`，控制器统一 `@RequestMapping(ApiConstants.API + "/xxx")`。
- **鉴权**：Sa-Token，请求头 `token`；默认全站需登录，白名单仅注册/登录、`/ws/chat`（握手拦截器自行校验）、`/files/**`（UUID 随机文件名）。管理接口按 `@SaCheckPermission("user:view")` 等方法级权限保护。
- **逻辑删除**：`@TableLogic deleted`（0/1），通过 `MyBatisPlusMetaObjectHandler` 自动填充。
- **MyBatis-Plus 插件**：`config/MybatisPlusConfig` 注册分页 + 乐观锁（`@Version`）拦截器；SQLite 不支持 `getGeneratedKeys`，主键统一 `ASSIGN_ID` 应用侧生成。

## Chat IM 模块

### 能力

- 会话类型：**单聊 / 群聊 / 频道（仅管理员发布，订阅者只读）**
- 消息类型：文本、图片、系统提示（tip，占用会话 seq，离线可补拉）
- 群管理：建群、邀请、踢人、设/撤管理员、改名、解散、退出（owner 不可退）
- 频道：创建、公开搜索、订阅
- 撤回：本人 2 分钟内；群 owner/admin、频道 owner 不限时；撤回不产生新 seq，重连后用 `/recalled?since=` 补偿
- 已读回执：`last_read_seq` 水位只增不减；单聊向对方推送 `read.update`

### 存储模型（读扩散）

- 消息按会话存一份，会话内 `seq` 单调递增（`UPDATE last_seq = last_seq + 1` + `SELECT`，事务内完成，绕开 `@Version` 热点行）；
- 未读数 `unread = conversation.last_seq - member.last_read_seq`，O(1) 计算，无写放大；
- 客户端 `clientMsgId` 唯一约束幂等 + 服务端 ACK + 重连按 `afterSeq` 增量补拉，WS 只负责在线实时投递。

### 数据表

| 表 | 说明 |
|---|---|
| `t_chat_conversation` | 会话；`code` 唯一、`single_key` 单聊唯一键、`last_seq` 水位、`visibility/announcement` 预留 |
| `t_chat_message` | 消息；`(conversation_id, seq)` 与 `(conversation_id, sender_id, client_msg_id)` 唯一；`status/recall_time` 撤回；`mentioned_user_ids` 预留 |
| `t_chat_conversation_member` | 成员；`(conversation_id, user_id)` 唯一；`role`、`last_read_seq`、`muted_until` 预留 |
| `t_sys_file` | 通用文件；`storage_type/storage_key` 与 `url` 解耦，为 OSS 迁移预留 |

### WebSocket 协议

端点：`GET /ws/chat?token={sa-token}`，文本帧，统一 envelope `{ "type": string, "data": object }`。

客户端 → 服务端：

| type | data |
|---|---|
| `ping` | `{}`（30s 心跳，服务端 90s 无帧踢连接） |
| `msg.send` | `{conversationCode, clientMsgId, contentType, content}` |
| `msg.recall` | `{conversationCode, messageCode}` |
| `read` | `{conversationCode, readSeq}` |

服务端 → 客户端：

| type | data |
|---|---|
| `pong` | `{}` |
| `msg.ack` | `{clientMsgId, messageCode, conversationCode, seq, createTime}` |
| `msg.new` | MessageVO（投递会话内所有在线成员，含发送者其他端） |
| `msg.recalled` | `{conversationCode, messageCode, seq, operatorCode}` |
| `read.update` | `{conversationCode, userCode, readSeq}` |
| `conv.dissolved` / `conv.removed` | `{conversationCode}` |
| `error` | `{code, message, clientMsgId?}` |
| `kick` | `{reason}`（禁用/删除/改密/登出联动关闭连接） |

### HTTP 接口（前缀 `/api/chat`，均需登录）

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/conversation/single` | `{targetUserCode}` 幂等创建单聊 |
| POST | `/conversation/group` | `{name, memberCodes[]}` 建群 |
| POST | `/conversation/channel` | `{name, description}` 建频道 |
| GET | `/conversation` | 我的会话列表（含未读、最后消息、成员数） |
| PUT / DELETE | `/conversation/{code}` | 改名/简介（owner/admin）、解散（owner） |
| POST | `/conversation/{code}/quit` | 退出（owner 不可退） |
| POST | `/conversation/{code}/subscribe` | 订阅频道（`inviteCode` 为私密频道预留） |
| GET / POST | `/conversation/{code}/members` | 成员列表、邀请 `{userCodes[]}` |
| DELETE | `/conversation/{code}/members/{userCode}` | 踢人 |
| PUT | `/conversation/{code}/admin` | `{userCode, grant}` 设/撤管理员 |
| POST | `/message` | HTTP 兜底发送（与 WS 共用 Service） |
| GET | `/conversation/{code}/messages` | `beforeSeq` 翻页 / `afterSeq` 增量补拉 |
| POST | `/conversation/{code}/recall` | `{messageCode}` 撤回 |
| GET | `/conversation/{code}/recalled?since=` | 撤回增量补偿（返回 messageCode 列表） |
| POST | `/conversation/{code}/read` | `{readSeq}` 已读上报 |
| GET | `/user/search` `/channel/search` | 用户搜索、公开频道搜索 |

### 图片消息

`POST /api/file`（multipart，jpg/png/gif/webp ≤ 5MB）返回 `fileCode` → 消息 content 存 JSON `{fileCode,width,height,size}` → VO 组装时注入 `url`。静态访问 `/files/**` 直出（随机 UUID 文件名即 capability URL）。

### 预留的扩展点

- **OSS**：`FileStorage` 接口（`store/resolveUrl`）+ `file.storage.type` 配置切换；`storage_key` 与 `url` 解耦，迁移只需搬对象 + 刷新 url 列；
- **多实例**：`MessageDispatcher` 接口，单机用 `LocalMessageDispatcher`（内存注册表扇出），扩容时新增 Redis pub/sub 实现，业务层零改动；
- **私密频道/邀请链接**：`visibility` 列 + 预留 `chat_invite` 表设计 + `subscribe` 的 `inviteCode` 参数；入群唯一入口 `ChatMemberService.join(userId, conv, role, JoinSource)`；
- **禁言/公告/@提醒**：`muted_until`、`announcement`、`mentioned_user_ids` 列已建，仅在单点校验处追加判断；
- **数据库升级**：seq 生成/幂等/存在性判断均采用两库通用写法（禁 `INSERT OR IGNORE`、布尔表达式映射），切 MySQL 仅需换 profile + 放开连接池。

## 测试

```bash
# 后端单元测试（chat 服务/权限矩阵/未读数 + 角色权限初始化集成测试）
cd backend && mvn test -Dtest="Chat*Test,RolePermissionInitTest"

# 全链路 E2E（需后端已启动；自建测试用户，覆盖单聊/群聊/频道/撤回/图片/越权）
node http/chat-e2e.mjs http://localhost:8080
```

`http/chat-test.http` 可在 IDEA HTTP Client 中逐条执行，用于手工冒烟。

## 账号与权限

- 注册即创建普通用户（默认分配 `user` 角色，无任何管理权限）；
- `admin` 角色需由管理员通过 `POST /api/user/{code}/roles` 授予，或直接维护 `t_sys_user_role` 表（参考 `db/grant.cjs`）；
- 内置角色 `admin` / `user` 不可删除；权限种子见 `RolePermissionInitTest`。
