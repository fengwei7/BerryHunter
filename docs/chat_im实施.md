# Chat IM 模块实施计划（完整版：文本/图片/群聊/频道/撤回）

## 总体设计

- **会话类型**：`type` 1=单聊、2=群聊、3=频道。频道=仅接收的广播会话（拥有者/管理员发布，订阅者只读）。
- **消息类型**：`content_type` 1=文本、2=图片、3=系统提示（tip，如"X 加入了群聊"）。**群事件一律写成 tip 消息占用 seq**，离线成员靠增量拉取天然补齐，无需单独事件同步通道。
- **可靠性模型**：WS 只做在线实时投递，HTTP 按 seq 增量拉取兜底；客户端 `clientMsgId` 幂等 + 服务端 ACK + 重连补拉。
- **存储模型**：读扩散——消息按会话存一份、会话内递增 `seq`；成员表 `last_read_seq`，未读 = `conversation.last_seq - member.last_read_seq`。
- **撤回**：消息软状态 `status=1` + `recall_time`，内容清空；WS 实时通知 + 重连后按 `recall_time` 拉撤回增量（撤回不产生新 seq，需独立补偿接口）。
- **图片**：本期本地磁盘存储 + 随机 UUID 文件名（不可猜测的 capability URL），但**存储走 `ChatFileStorage` 接口抽象**，OSS 只换实现；消息 content 只存 `fileId`，URL 在 VO 组装时从 chat_file 解析，存储迁移对历史消息透明。
- **鉴权**：HTTP 走现有 Sa-Token 拦截器（登录即可，无管理权限要求）；WS 握手 `?token=` 调 `StpUtil.getLoginIdByToken()`，`SaTokenConfig.notMatch` 增加 `/ws/chat`。
- **多端在线**：`userId -> Set<WebSocketSession>` 注册表，`ConcurrentWebSocketSessionDecorator` 保证发送线程安全；**投递走 `MessageDispatcher` 接口**，本期本地内存实现，多实例时换 Redis pub/sub 实现，业务层零改动。
- **扩展性总原则**：所有"本期不做但将来要做"的能力（OSS/私密频道/邀请链接/转让 owner/禁言/公告/@提醒/消息搜索/多实例）均通过**建表时预留列 + 接口隔离 + 单点收口**预留，详见第八节；升级只加实现/加接口，不改已有业务代码与协议。

## 一、表结构（SQLite DDL）

新增 `db/chat-schema.sql` + `db/chat-init.cjs`（沿用 `grant.cjs` 的 node:sqlite 方式）。**UNIQUE 全部 CREATE TABLE 内联**，执行后查 `sqlite_master` 验证。四表均含 BaseEntity 公共列（id/create_time/update_time/create_by/update_by/version/deleted）。

### chat_conversation
| 列 | 类型 | 说明 |
|---|---|---|
| type | INTEGER | 1单聊 / 2群聊 / 3频道 |
| single_key | TEXT | 单聊唯一键 `min(userId):max(userId)`，**UNIQUE**，其余类型 NULL |
| name | TEXT | 群/频道名；单聊 NULL（展示取对方昵称） |
| description | TEXT | 频道简介，其余 NULL |
| owner_id | INTEGER | 群主/频道拥有者；单聊 NULL |
| last_seq | INTEGER DEFAULT 0 | 会话消息序号水位 |
| last_message_id | INTEGER | 冗余最后一条消息 id（列表摘要） |
| visibility | INTEGER DEFAULT 0 | **预留**：0公开 / 1私密（私密频道/邀请链接用），本期恒 0，搜索接口固定过滤 visibility=0 |
| announcement | TEXT | **预留**：群公告，本期不写不读 |

### chat_message
| 列 | 类型 | 说明 |
|---|---|---|
| conversation_id | INTEGER | |
| seq | INTEGER | **UNIQUE(conversation_id, seq)** |
| sender_id | INTEGER | tip 消息为 0 |
| client_msg_id | TEXT | **UNIQUE(conversation_id, sender_id, client_msg_id)**；tip 由服务端生成 |
| content_type | INTEGER | 1文本 / 2图片 / 3tip |
| content | TEXT | 文本=原文(≤2000字符)；图片=JSON `{fileId,width,height,size}`（**不含 url**，VO 组装时按 fileId 查 chat_file 解析，存储迁移透明）；tip=提示文案 |
| status | INTEGER DEFAULT 0 | 0正常 / 1已撤回 |
| recall_time | TEXT | 撤回时间，增量补偿用 |
| mentioned_user_ids | TEXT | **预留**：@提醒的 userId JSON 数组，本期恒 NULL；content 保持明文可索引，为将来 FULLTEXT/ES 搜索留路 |

索引：`(conversation_id, seq)`、`(conversation_id, status, recall_time)`。

### chat_conversation_member
| 列 | 类型 | 说明 |
|---|---|---|
| conversation_id | INTEGER | **UNIQUE(conversation_id, user_id)** |
| user_id | INTEGER | |
| role | INTEGER DEFAULT 0 | 0普通成员/订阅者，1管理员，2拥有者（role 模型天然支持将来"转让 owner"=单事务内互换两行 role） |
| last_read_seq | INTEGER DEFAULT 0 | 已读水位，只增不减 |
| muted_until | TEXT | **预留**：成员禁言截止时间，本期恒 NULL；发言校验单点收口，将来在此处加一个判断即可 |

### chat_file
| 列 | 类型 | 说明 |
|---|---|---|
| uploader_id | INTEGER | |
| original_name | TEXT | 原始文件名 |
| storage_type | TEXT | 存储实现标识：`local`（将来 `oss`/`s3`），**预留** |
| storage_key | TEXT | 存储内相对键 `chat/{yyyyMM}/{uuid}.{ext}`，与访问 URL 解耦，迁移时按 key 搬对象 |
| url | TEXT | 当前访问地址（local 为 `/files/chat/...`，OSS 为外链/CDN 域名），**可由 storage_type+key 重算**，迁移时批量刷新 |
| size | INTEGER | 字节数 |
| mime_type | TEXT | |

### seq 生成与并发
发消息单事务内：`UPDATE chat_conversation SET last_seq = last_seq + 1 WHERE id=?` → `SELECT last_seq` → INSERT message（自定义 Mapper SQL，**绕开 BaseEntity @Version**，避免热点行乐观锁冲突）。SQLite pool=1 天然串行；MySQL 靠行锁+事务。事务提交后再 WS 推送。tip 消息复用同一发送路径。

## 二、权限矩阵（服务端统一在 Service 层校验）

| 操作 | 单聊 | 群聊 | 频道 |
|---|---|---|---|
| 发消息 | 成员 | 成员 | **仅 role≥1** |
| 撤回 | 本人 2 分钟内 | 本人 2 分钟内；owner/admin 不限时 | 发布者本人 2 分钟内；owner 不限时 |
| 邀请/添加成员 | — | owner/admin | owner/admin |
| 踢人 | — | owner/admin（不可踢 owner） | owner/admin |
| 改名/改简介 | — | owner/admin | owner/admin |
| 设/撤管理员 | — | owner | owner |
| 解散 | — | owner | owner |
| 退出 | — | 普通成员/admin（owner 须先转让或解散） | 订阅者随时 |
| 订阅 | — | — | 任意登录用户（搜索后订阅） |

解散=会话与成员逻辑删除 + tip 前置通知 + WS `conv.dissolved` 通知在线成员移除会话。所有会话级操作先校验 member 存在（订阅/搜索除外），否则 `BusinessException(403)`。

## 三、WS 消息协议

端点 `GET /ws/chat?token={token}`，JSON 文本帧，envelope `{type, data}`。

**客户端 → 服务端**
| type | data |
|---|---|
| `ping` | `{}`（30s 一次） |
| `msg.send` | `{conversationId, clientMsgId, contentType, content}`（图片 content 为上传后的 JSON） |
| `msg.recall` | `{conversationId, messageId}` |
| `read` | `{conversationId, readSeq}` |

**服务端 → 客户端**
| type | data |
|---|---|
| `pong` | `{}` |
| `msg.ack` | `{clientMsgId, messageId, conversationId, seq, createTime}`（重复 clientMsgId 回已有消息信息） |
| `msg.new` | MessageVO 全量（含 tip；投递给会话内所有在线成员，含发送者其他端） |
| `msg.recalled` | `{conversationId, messageId, seq, operatorId}` |
| `read.update` | `{conversationId, userId, readSeq}`（仅单聊推送给对方） |
| `conv.dissolved` | `{conversationId}` |
| `error` | `{code, message, clientMsgId?}`（业务错误不关连接） |
| `kick` | `{reason}`（账号禁用/踢下线联动 system 模块） |

**连接管理**：session 记 `lastActiveTime`，`@Scheduled(30s)` 关闭空闲 >90s 连接；关闭时清理注册表。

## 四、HTTP 接口清单（前缀 /api/chat，均需登录）

### 会话
| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/conversation/single` `{targetUserId}` | 幂等创建/返回单聊（single_key），落两条 member |
| POST | `/conversation/group` `{name, memberIds[]}` | 建群，创建者 role=2，初始成员 role=0，写建群 tip |
| POST | `/conversation/channel` `{name, description}` | 建频道，创建者 role=2 |
| GET | `/conversation` | 我的会话列表 ConversationVO（对方信息/群名、lastMessage 摘要、unreadCount、myRole），按最后消息时间倒序 |
| PUT | `/conversation/{id}` `{name, description}` | 改名/简介（owner/admin） |
| DELETE | `/conversation/{id}` | 解散（owner） |
| POST | `/conversation/{id}/quit` | 退出 |

### 成员
| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/conversation/{id}/members` | 成员列表（含 role、username、nickname） |
| POST | `/conversation/{id}/members` `{userIds[]}` | 邀请（owner/admin），写加入 tip |
| DELETE | `/conversation/{id}/members/{userId}` | 踢人，写移除 tip + WS 通知被踢者 |
| PUT | `/conversation/{id}/admin` `{userId, grant}` | 设/撤管理员（owner） |

### 消息与已读
| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/message` `{conversationId, clientMsgId, contentType, content}` | HTTP 兜底发送（与 WS 共用 Service），返回 MessageVO |
| GET | `/conversation/{id}/messages` | `beforeSeq+limit(20)` 向上翻页 或 `afterSeq+limit(100)` 增量补拉，二选一，seq 升序 |
| POST | `/conversation/{id}/recall` `{messageId}` | HTTP 撤回兜底（与 WS 共用 Service） |
| GET | `/conversation/{id}/recalled?since={time}` | 撤回增量补偿，返回 `{messageIds[]}` |
| POST | `/conversation/{id}/read` `{readSeq}` | 已读上报，条件 UPDATE 保证水位只增（两库通用） |

### 频道发现与用户
| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/channel/search?keyword` | 公开频道搜索（名称模糊，limit 20，含订阅状态） |
| POST | `/conversation/{id}/subscribe` | 订阅频道；可选 `inviteCode` 参数**本期预留忽略**（将来私密频道凭码订阅，见 8.2） |
| GET | `/user/search?keyword` | 搜用户（id/username/nickname，排除自己，limit 20） |

### 文件
| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/file` (multipart) | 仅 jpg/png/gif/webp，≤5MB；经 `ChatFileStorage` 存储（本期 local：`uploads/chat/{yyyyMM}/{uuid}.{ext}`），落 chat_file，返回 `{fileId,url,width,height,size}`（宽高用 ImageIO 读取） |

静态资源：`WebMvcConfigurer.addResourceHandlers` 映射 `/files/**` → `file:uploads/`；`SaTokenConfig.notMatch` 增加 `/files/**`（UUID 文件名不可猜测）；`spring.servlet.multipart.max-file-size=5MB`。

## 五、文件划分

### 后端
```
backend/pom.xml                                   # + spring-boot-starter-websocket
com/berry/backend/
  config/WebSocketConfig.java                     # @EnableWebSocket + handler + 握手拦截器
  config/SaTokenConfig.java                       # notMatch += /ws/chat, /files/**
  config/ChatFileConfig.java                      # 静态资源映射 + chat.storage.type / chat.storage.local.base-dir 配置项
  modules/chat/
    controller/ChatConversationController.java    # 会话 CRUD/quit/subscribe
    controller/ChatMemberController.java          # 成员管理
    controller/ChatMessageController.java         # 发送/翻页/撤回/已读/撤回补偿
    controller/ChatFileController.java            # 上传
    controller/ChatSearchController.java          # user/channel 搜索
    service/ChatConversationService.java / ChatMemberService.java / ChatMessageService.java / ChatFileService.java
    service/impl/…ServiceImpl.java                # 权限矩阵统一在 Service 校验
    repository/ChatConversationRepository.java / ChatMessageRepository.java / ChatConversationMemberRepository.java / ChatFileRepository.java
    mapper/ChatConversationMapper.java            # incrLastSeq 自定义 SQL
    mapper/ChatMessageMapper.java / ChatConversationMemberMapper.java / ChatFileMapper.java
    entity/ChatConversation.java / ChatMessage.java / ChatConversationMember.java / ChatFile.java
    dto/SingleConversationDTO / GroupCreateDTO / ChannelCreateDTO / ConversationUpdateDTO / MemberAddDTO / AdminGrantDTO / SendMessageDTO / RecallDTO / ReadReportDTO
    vo/ConversationVO / MessageVO / MemberVO / ChatUserVO / ChannelSearchVO / FileVO
    convert/ChatMessageConvert / ChatConversationConvert / ChatMemberConvert   # MapStruct；MessageVO 组装时解析图片 url
    storage/ChatFileStorage.java                  # 接口：store/delete/resolveUrl
    storage/LocalFileStorage.java                 # @ConditionalOnProperty(chat.storage.type=local)，OSS 实现将来同包追加
    dispatch/MessageDispatcher.java               # 接口：dispatchToConversation/dispatchToUser（撤回/已读/解散通知同走此口）
    dispatch/LocalMessageDispatcher.java          # 基于 SessionManager 扇出；多实例时换 Redis 实现
    websocket/ChatWebSocketHandler / ChatHandshakeInterceptor / WebSocketSessionManager / WsEnvelope / WsTypeConstants
db/chat-schema.sql / db/chat-init.cjs
http/chat-test.http
uploads/chat/                                     # 运行时生成，加入 .gitignore
```

### 前端
```
frontend/vite.config.ts                           # proxy += '/ws'(ws:true)、'/files'
src/api/chat.ts                                   # 全部 HTTP API + 类型
src/composables/useChatSocket.ts                  # 连接/指数退避重连(1s→30s)/30s心跳/帧分发/发送队列
src/stores/chat.ts                                # 会话列表、按会话消息缓存、pending(clientMsgId)、未读、已读、撤回处理
src/views/chat/ChatView.vue                       # 左右布局
src/views/chat/components/ConversationList.vue    # 会话列表 + 未读徽标 + 新建入口
src/views/chat/components/MessagePanel.vue        # 消息流 + 向上翻页 + 撤回右键菜单(2分钟内)
src/views/chat/components/MessageBubble.vue       # 文本/图片(点击预览)/tip/已撤回 四态渲染
src/views/chat/components/ChatInput.vue           # 文本输入 + 图片上传(naive-ui upload，先传后发)
src/views/chat/components/CreateConversationModal.vue  # 单聊/群聊/频道 三 Tab
src/views/chat/components/GroupManageDrawer.vue   # 成员列表/邀请/踢人/设管理员/改名/解散/退出；频道订阅者仅见"退出订阅"
src/views/chat/components/ChannelSearchModal.vue  # 频道搜索 + 订阅
src/router/index.ts                               # /chat 路由（requiresAuth）
src/layouts/AdminLayout.vue                       # 菜单"聊天"
```

**前端关键行为**：发送乐观上屏(pending)→`msg.ack` 转成功，10s 无 ACK 标失败可重发(同 clientMsgId)；重连后按本地 maxSeq `afterSeq` 补拉 + 按上次同步时间拉 `recalled` 补偿；图片先 `/file` 上传拿 URL 再 `msg.send`；频道订阅者隐藏输入框显示"仅接收"；窗口聚焦且在会话内时自动上报 read；单聊展示对方"已读"状态。

## 六、分阶段实施

1. **阶段 1 — 数据层与文件基建**：pom 依赖；DDL + chat-init.cjs + sqlite_master 验证；entity/mapper/repository；文件上传/静态映射/大小限制。
2. **阶段 2 — 单聊全链路**：会话/消息 Service + HTTP 接口；WS 全套（config/握手/SessionManager/handler/心跳/kick 联动）；前端骨架（代理/api/socket/store/ChatView/单聊 UI）。**里程碑：双浏览器单聊实时收发+离线补拉可用**。
3. **阶段 3 — 图片消息**：前端上传+预览+图片气泡；后端 content JSON 校验（fileId 必须存在且为本人上传）。
4. **阶段 4 — 群聊**：建群/成员管理/权限矩阵/tip 消息/解散退出；前端 CreateConversationModal、GroupManageDrawer、tip 渲染。
5. **阶段 5 — 频道**：创建/搜索/订阅/发布权限；前端频道 Tab、搜索订阅、只读输入区。
6. **阶段 6 — 撤回与已读完善**：撤回 Service（时限+权限）、WS 通知、recalled 补偿接口；前端右键撤回、已撤回占位、单聊已读展示。
7. **阶段 7 — 端到端验证**：双/三账号多浏览器场景清单（见测试计划），修复收尾。

## 七、SQLite → MySQL 切换注意点

- DDL 另写 MySQL 版：`BIGINT AUTO_INCREMENT`、`DATETIME(3)`、`utf8mb4`，唯一索引同名重建。
- 时间统一 `LocalDateTime`；SQLite 依赖现有 JDBC URL 的 `date_class=TEXT` 参数，MySQL 无需。
- **seq 递增的 UPDATE+SELECT 必须在同一事务内**（MySQL 行锁是正确性关键，SQLite 靠 pool=1 串行）；切 MySQL 时放开 `maximum-pool-size: 1`。
- 幂等用"捕获 DuplicateKeyException + 查回"，存在性用 COUNT(1)；禁用 `INSERT OR IGNORE`、布尔表达式直接映射等 SQLite 专有/踩坑写法。
- 分页用 MP `Page` 方言自适应；撤回补偿的 `recall_time > ?` 比较依赖 TEXT 时间格式字典序（现有格式 `yyyy-MM-dd HH:mm:ss.SSS` 满足），MySQL DATETIME 天然满足。
- 上传目录 `chat.storage.local.base-dir` 做成配置项，部署迁移时与数据库一起迁移。
- **预留列（visibility/announcement/muted_until/mentioned_user_ids/storage_type/storage_key）必须同步出现在 MySQL 版 DDL**，保持两库 schema 一致，避免将来启用功能时再动表。

## 八、架构预留与升级路径（本期不实现，但结构上已留好）

### 8.1 OSS 存储
- `ChatFileStorage` 接口（store/delete/resolveUrl），`chat.storage.type` 配置切换；本期仅 `LocalFileStorage`，将来新增 `OssFileStorage` 实现 + 配置即切换，业务代码零改动。
- chat_file 存 `storage_type + storage_key`，url 是可重算的派生值；消息 content 只引用 fileId。**历史数据迁移脚本 = 按 key 搬对象 + 批量刷新 url 列**，不动消息表。
- 静态资源映射 `/files/**` 仅 local 实现需要；OSS 实现下前端直接用外链，协议与前端无需变化。

### 8.2 私密频道 / 邀请链接
- `visibility` 列已建：私密频道 = 创建时置 1 + 搜索过滤（已固定过滤 visibility=0），无需改表。
- 邀请链接 = 将来新增 `chat_invite` 表（code → conversationId + 有效期 + 使用次数），`subscribe` 接口**本期即预留可选 `inviteCode` 参数**（本期忽略），将来私密频道凭码订阅走同一入口。
- 所有"用户进入会话"的路径收口到 `ChatMemberService.join(userId, convId, source)` 单方法，邀请链接/审批入群等新入口只加 source 分支。

### 8.3 群能力扩展（转让/禁言/公告/@提醒/搜索）
- **转让 owner**：role 模型已支持，将来加一个接口在单事务内互换两行 role + 写 tip，无 schema 变更。
- **禁言**：`muted_until` 列已建；发言权限校验统一收口在 `ChatMessageService` 的成员校验处，将来加"muted_until > now 则拒绝"一个判断。
- **公告**：`announcement` 列已建，将来 PUT /conversation/{id} 扩字段 + 写 tip 即可。
- **@提醒**：`mentioned_user_ids` 列已建；将来发送时解析 @、落库、在 dispatcher 投递时附带 mention 标记，未读@数可由该列 + last_read_seq 推导。
- **消息搜索**：content 明文落库、不做应用层加密；MySQL 阶段可加 FULLTEXT 索引，更大规模接 ES 时以 chat_message 为同步源（seq 单调递增天然适合做增量同步游标）。

### 8.4 规模升级路径（单体+SQLite → MySQL → 多实例）
- **第一级（本期）**：单体 + SQLite pool=1 + 内存注册表 + LocalMessageDispatcher，百人级。
- **第二级（切 MySQL）**：换 profile + MySQL DDL，放开连接池；seq 的 UPDATE+SELECT 靠行锁+事务保证正确（已按此设计）；读扩散模型下未读数 O(1) 计算，万人群也不会写放大。**业务代码零改动**。
- **第三级（多实例）**：新增 `RedisMessageDispatcher`（Redis pub/sub 广播，各节点 SessionManager 只管本地连接）+ Sa-Token 接 Redis 共享会话；WS 握手无需 sticky session（任意节点可连，投递靠广播）。**只加实现类，Service/协议/前端不动**。
- **第四级（更大规模）**：消息落库异步化（发送路径已是"落库→dispatch"两段式，中间可插队列）；seq 生成可换号段/Redis INCR（收口在 `ChatConversationRepository.incrLastSeq` 单点）；频道扇出改 MQ 消费组。
- **约束纪律**（保证上述路径成立）：禁止 SQLite 专有 SQL；禁止在 JVM 内缓存会话/成员状态（一切以 DB 为准，注册表只存连接）；所有跨节点会涉及的动作（投递/踢人/撤回通知）必须走 MessageDispatcher 接口，不得直接调 SessionManager。

## 测试计划

- **单测**（JUnit5+Mockito，沿用现有风格）：seq 递增、clientMsgId 幂等、未读计算、read 水位单调、权限矩阵逐格校验（频道订阅者发言 403、群成员踢人 403 等）、撤回时限/越权撤回、解散后访问 403。
- **冒烟**：`http/chat-test.http` 覆盖全部接口正常/越权路径 + 上传类型/大小拒绝。
- **E2E**（多浏览器）：单聊实时/离线补拉/断网重发去重；群聊邀请-踢人 tip 离线可见、解散后会话消失；频道订阅者收消息但无输入框、owner 发布多订阅者同时收到；撤回 2 分钟内成功/超时拒绝/对方实时变占位/离线方重连后变占位；图片上传-发送-预览；心跳超时踢连接。

## 假设与边界

- 本期实现：文本/图片/单聊/群聊/频道（公开）/撤回/已读；不做缩略图（原图直出，≤5MB）。
- **本期不实现但已按第八节预留**：OSS、私密频道/邀请链接、转让 owner、禁言/公告/@提醒/消息搜索、Redis/MQ 多实例——预留列已进 DDL、扩展点已接口化，启用时不改已有业务代码。
- 群/频道规模按百人级设计验证，架构上限见 8.4 升级路径，无单点锁死。