-- ============================================================
-- Fullstack App 全量建表脚本（SQLite 版）
-- 表名统一 t_ 前缀；对外以 code 标识，自增 id 仅内部关联使用
-- UNIQUE 约束全部 CREATE TABLE 内联（SQLite 不支持后补约束）
-- ============================================================

-- ----------------------------
-- 权限
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_permission (
    id          INTEGER PRIMARY KEY,                       -- 自增主键
    code        TEXT NOT NULL UNIQUE,                      -- 权限编码（对外标识）
    name        TEXT NOT NULL,                             -- 权限名称
    type        TEXT NOT NULL,                             -- 类型：API / MENU / BUTTON
    parent_id   INTEGER,                                   -- 父权限 id（树形结构预留）
    sort        INTEGER,                                   -- 排序号
    status      INTEGER NOT NULL,                          -- 状态：0禁用 / 1启用
    remark      TEXT,                                      -- 备注
    create_by   TEXT,                                      -- 创建人
    create_time TEXT,                                      -- 创建时间
    update_by   TEXT,                                      -- 更新人
    update_time TEXT,                                      -- 更新时间
    deleted     INTEGER NOT NULL DEFAULT 0,                -- 逻辑删除：0正常 / 1已删
    version     INTEGER NOT NULL DEFAULT 1                 -- 乐观锁版本号
);

-- ----------------------------
-- 角色
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_role (
    id          INTEGER PRIMARY KEY,                       -- 自增主键
    code        TEXT NOT NULL UNIQUE,                      -- 角色编码（对外标识）
    name        TEXT NOT NULL,                             -- 角色名称
    remark      TEXT,                                      -- 备注
    sort        INTEGER,                                   -- 排序号
    status      INTEGER NOT NULL,                          -- 状态：0禁用 / 1启用
    create_by   TEXT,                                      -- 创建人
    create_time TEXT,                                      -- 创建时间
    update_by   TEXT,                                      -- 更新人
    update_time TEXT,                                      -- 更新时间
    deleted     INTEGER NOT NULL DEFAULT 0,                -- 逻辑删除
    version     INTEGER NOT NULL DEFAULT 1                 -- 乐观锁版本号
);

-- ----------------------------
-- 角色-权限关联
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_role_permission (
    id              INTEGER PRIMARY KEY,                   -- 自增主键
    role_id         INTEGER NOT NULL,                      -- 角色 id
    permission_id   INTEGER NOT NULL,                      -- 权限 id
    role_code       TEXT NOT NULL,                         -- 角色编码（冗余，便于查询）
    permission_code TEXT NOT NULL,                         -- 权限编码（冗余，便于查询）
    CONSTRAINT uk_sys_role_permission UNIQUE (role_id, permission_id)
);

-- ----------------------------
-- 用户
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_user (
    id          INTEGER PRIMARY KEY,                       -- 自增主键
    username    TEXT NOT NULL UNIQUE,                      -- 用户名（登录用）
    password    TEXT NOT NULL,                             -- BCrypt 加密密码
    code        TEXT NOT NULL UNIQUE,                      -- 用户编码（对外标识）
    nickname    TEXT,                                      -- 昵称
    avatar      TEXT,                                      -- 头像 URL
    email       TEXT UNIQUE,                               -- 邮箱
    phone       TEXT UNIQUE,                               -- 手机号
    gender      INTEGER,                                   -- 性别：0未知 / 1男 / 2女
    remark      TEXT,                                      -- 备注
    status      INTEGER NOT NULL,                          -- 状态：0禁用 / 1启用
    create_by   TEXT,                                      -- 创建人
    create_time TEXT,                                      -- 创建时间
    update_by   TEXT,                                      -- 更新人
    update_time TEXT,                                      -- 更新时间
    deleted     INTEGER NOT NULL DEFAULT 0,                -- 逻辑删除
    version     INTEGER NOT NULL DEFAULT 1                 -- 乐观锁版本号
);

-- ----------------------------
-- 用户-角色关联
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_user_role (
    id          INTEGER PRIMARY KEY,                       -- 自增主键
    user_id     INTEGER NOT NULL,                          -- 用户 id
    role_id     INTEGER NOT NULL,                          -- 角色 id
    user_code   TEXT NOT NULL,                             -- 用户编码（冗余）
    username    TEXT NOT NULL,                             -- 用户名（冗余）
    role_code   TEXT NOT NULL,                             -- 角色编码（冗余）
    CONSTRAINT uk_sys_user_role UNIQUE (user_id, role_id)
);

-- ----------------------------
-- 通用文件（chat 图片消息等业务共用）
-- storage_type / storage_key 为 OSS 迁移预留：url 是可重算的派生值
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_file (
    id            INTEGER PRIMARY KEY,                     -- 自增主键
    code          TEXT NOT NULL UNIQUE,                    -- 文件编码（对外标识）
    uploader_id   INTEGER NOT NULL,                        -- 上传者用户 id
    original_name TEXT,                                    -- 原始文件名
    storage_type  TEXT NOT NULL DEFAULT 'local',           -- 存储类型：local / oss
    storage_key   TEXT NOT NULL,                           -- 存储路径/Key
    url           TEXT NOT NULL,                           -- 访问 URL
    size          INTEGER NOT NULL,                        -- 文件大小（字节）
    mime_type     TEXT,                                    -- MIME 类型
    create_by     TEXT,                                    -- 创建人
    create_time   TEXT,                                    -- 创建时间
    update_by     TEXT,                                    -- 更新人
    update_time   TEXT,                                    -- 更新时间
    deleted       INTEGER NOT NULL DEFAULT 0,              -- 逻辑删除
    version       INTEGER NOT NULL DEFAULT 1               -- 乐观锁版本号
);

-- ============================================================
-- Chat IM 模块
-- 对外以 code（UUID）标识，自增 id 仅内部关联使用
-- 预留列（visibility / announcement / muted_until / mentioned_user_ids）
-- 本期不写不读，但必须同步出现在 db_init_mysql.sql 中
-- ============================================================

-- ----------------------------
-- 会话（单聊 / 群聊 / 频道）
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_chat_conversation (
    id              INTEGER PRIMARY KEY,                   -- 自增主键
    code            TEXT NOT NULL UNIQUE,                  -- 会话编码（对外标识）
    type            INTEGER NOT NULL,                      -- 类型：1单聊 / 2群聊 / 3频道
    single_key      TEXT UNIQUE,                           -- 单聊唯一键（userA_userB 排序拼接）
    name            TEXT,                                  -- 会话名称
    description     TEXT,                                  -- 会话描述
    owner_id        INTEGER,                               -- 群主/频道主用户 id
    last_seq        INTEGER NOT NULL DEFAULT 0,            -- 当前最大消息序号
    last_message_id INTEGER,                               -- 最后一条消息 id
    visibility      INTEGER NOT NULL DEFAULT 0,            -- 可见性：0公开 / 1私有（预留）
    announcement    TEXT,                                  -- 群公告（预留）
    create_by       TEXT,                                  -- 创建人
    create_time     TEXT,                                  -- 创建时间
    update_by       TEXT,                                  -- 更新人
    update_time     TEXT,                                  -- 更新时间
    deleted         INTEGER NOT NULL DEFAULT 0,            -- 逻辑删除
    version         INTEGER NOT NULL DEFAULT 1             -- 乐观锁版本号
);

-- ----------------------------
-- 消息
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_chat_message (
    id                  INTEGER PRIMARY KEY,               -- 自增主键
    code                TEXT NOT NULL UNIQUE,              -- 消息编码（对外标识）
    conversation_id     INTEGER NOT NULL,                  -- 所属会话 id
    seq                 INTEGER NOT NULL,                  -- 会话内序号（连续递增）
    sender_id           INTEGER NOT NULL,                  -- 发送者用户 id
    client_msg_id       TEXT NOT NULL,                     -- 客户端消息 id（幂等去重）
    content_type        INTEGER NOT NULL,                  -- 内容类型：1文本 / 2图片 / 3系统提示
    content             TEXT,                              -- 消息内容（图片时为 JSON）
    status              INTEGER NOT NULL DEFAULT 0,        -- 状态：0正常 / 1已撤回
    recall_time         TEXT,                              -- 撤回时间
    mentioned_user_ids  TEXT,                              -- @用户 id 列表（预留）
    create_by           TEXT,                              -- 创建人
    create_time         TEXT,                              -- 创建时间
    update_by           TEXT,                              -- 更新人
    update_time         TEXT,                              -- 更新时间
    deleted             INTEGER NOT NULL DEFAULT 0,        -- 逻辑删除
    version             INTEGER NOT NULL DEFAULT 1,        -- 乐观锁版本号
    CONSTRAINT uk_chat_msg_conv_seq UNIQUE (conversation_id, seq),
    CONSTRAINT uk_chat_msg_client UNIQUE (conversation_id, sender_id, client_msg_id)
);

CREATE INDEX IF NOT EXISTS idx_chat_msg_conv_seq ON t_chat_message (conversation_id, seq);
CREATE INDEX IF NOT EXISTS idx_chat_msg_recall ON t_chat_message (conversation_id, status, recall_time);

-- ----------------------------
-- 会话成员
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_chat_conversation_member (
    id              INTEGER PRIMARY KEY,                   -- 自增主键
    conversation_id INTEGER NOT NULL,                      -- 会话 id
    user_id         INTEGER NOT NULL,                      -- 用户 id
    role            INTEGER NOT NULL DEFAULT 0,            -- 角色：0成员 / 1管理员 / 2群主
    last_read_seq   INTEGER NOT NULL DEFAULT 0,            -- 已读消息序号
    muted_until     TEXT,                                  -- 禁言截止时间（预留）
    create_by       TEXT,                                  -- 创建人
    create_time     TEXT,                                  -- 创建时间
    update_by       TEXT,                                  -- 更新人
    update_time     TEXT,                                  -- 更新时间
    deleted         INTEGER NOT NULL DEFAULT 0,            -- 逻辑删除
    version         INTEGER NOT NULL DEFAULT 1,            -- 乐观锁版本号
    CONSTRAINT uk_chat_member_conv_user UNIQUE (conversation_id, user_id)
);

-- ============================================================
-- Game 游戏模块
-- ============================================================

-- ----------------------------
-- 玩家藏身处存档
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_game_hideout (
    id              INTEGER PRIMARY KEY,
    user_id         INTEGER NOT NULL UNIQUE,
    rubles          INTEGER NOT NULL DEFAULT 0,
    hideout_level   INTEGER NOT NULL DEFAULT 1,
    facility_levels TEXT,
    safe_box_size   INTEGER NOT NULL DEFAULT 1,
    stash_items     TEXT,
    loadout_presets TEXT,
    create_by       TEXT,
    create_time     TEXT,
    update_by       TEXT,
    update_time     TEXT,
    deleted         INTEGER NOT NULL DEFAULT 0,
    version         INTEGER NOT NULL DEFAULT 1,
    CONSTRAINT uk_game_hideout_user UNIQUE (user_id)
);

-- ----------------------------
-- 角色属性与技能
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_game_character (
    id               INTEGER PRIMARY KEY,
    user_id          INTEGER NOT NULL UNIQUE,
    health_max       INTEGER NOT NULL DEFAULT 100,
    stamina_max      INTEGER NOT NULL DEFAULT 100,
    carry_weight_max INTEGER NOT NULL DEFAULT 30,
    skills           TEXT,
    stats            TEXT,
    create_by        TEXT,
    create_time      TEXT,
    update_by        TEXT,
    update_time      TEXT,
    deleted          INTEGER NOT NULL DEFAULT 0,
    version          INTEGER NOT NULL DEFAULT 1,
    CONSTRAINT uk_game_character_user UNIQUE (user_id)
);

-- ----------------------------
-- 战局日志
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_game_raid_log (
    id               INTEGER PRIMARY KEY,
    user_id          INTEGER NOT NULL,
    raid_id          TEXT NOT NULL UNIQUE,
    map_id           TEXT,
    map_seed         TEXT,
    duration_seconds INTEGER,
    status           INTEGER,
    loot_value       INTEGER,
    kills_ai         INTEGER NOT NULL DEFAULT 0,
    kills_player     INTEGER NOT NULL DEFAULT 0,
    loot_items       TEXT,
    lost_items       TEXT,
    exp_gained       TEXT,
    create_time      TEXT,
    CONSTRAINT uk_game_raid_log_raid UNIQUE (raid_id)
);

CREATE INDEX IF NOT EXISTS idx_game_raid_log_user ON t_game_raid_log (user_id);

-- ----------------------------
-- 商人商品（每日刷新）
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_game_trader_goods (
    id                   INTEGER PRIMARY KEY,
    trader_id            TEXT NOT NULL,
    item_id              TEXT NOT NULL,
    price                INTEGER NOT NULL,
    currency             TEXT NOT NULL DEFAULT 'rubles',
    stock                INTEGER NOT NULL DEFAULT -1,
    loyalty_level        INTEGER NOT NULL DEFAULT 1,
    barter_requirements  TEXT,
    reset_time           TEXT,
    create_time          TEXT,
    update_time          TEXT
);

-- ----------------------------
-- 商人任务定义
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_game_trader_quest (
    id                   INTEGER PRIMARY KEY,
    trader_id            TEXT NOT NULL,
    code                 TEXT NOT NULL UNIQUE,
    title                TEXT NOT NULL,
    description          TEXT,
    objectives           TEXT,
    rewards              TEXT,
    loyalty_level        INTEGER NOT NULL DEFAULT 1,
    prerequisite_quest_id INTEGER,
    sort_order           INTEGER NOT NULL DEFAULT 0,
    create_by            TEXT,
    create_time          TEXT,
    update_by            TEXT,
    update_time          TEXT,
    deleted              INTEGER NOT NULL DEFAULT 0,
    version              INTEGER NOT NULL DEFAULT 1,
    CONSTRAINT uk_game_trader_quest_code UNIQUE (code)
);

-- ----------------------------
-- 玩家任务进度
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_game_player_quest (
    id                   INTEGER PRIMARY KEY,
    user_id              INTEGER NOT NULL,
    quest_id             INTEGER NOT NULL,
    status               INTEGER NOT NULL DEFAULT 0,
    objectives_progress  TEXT,
    complete_time        TEXT,
    create_time          TEXT,
    update_time          TEXT,
    CONSTRAINT uk_game_player_quest_user_quest UNIQUE (user_id, quest_id)
);

-- ----------------------------
-- 配置表版本（热更新用）
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_game_config_version (
    id            INTEGER PRIMARY KEY,
    config_name   TEXT NOT NULL UNIQUE,
    version       TEXT NOT NULL,
    content_hash  TEXT,
    content       TEXT,
    create_time   TEXT,
    update_time   TEXT,
    CONSTRAINT uk_game_config_name UNIQUE (config_name)
);
