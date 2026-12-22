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
