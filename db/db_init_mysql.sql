-- ============================================================
-- Fullstack App 全量建表脚本（MySQL 8 / utf8mb4）
-- 表名统一 t_ 前缀；对外以 code 标识，自增 id 仅内部关联使用
-- 应用侧 ID 生成（JsSafeIdGenerator），AUTO_INCREMENT 仅作兜底
-- 预留列与 SQLite 版保持一致：visibility / announcement / muted_until / mentioned_user_ids
-- ============================================================

CREATE DATABASE IF NOT EXISTS berry DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE berry;

-- ----------------------------
-- 权限
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_permission (
    id          BIGINT NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    code        VARCHAR(64)  NOT NULL COMMENT '权限编码（对外标识）',
    name        VARCHAR(64)  NOT NULL COMMENT '权限名称',
    type        VARCHAR(16)  NOT NULL COMMENT '类型：API / MENU / BUTTON',
    parent_id   BIGINT       COMMENT '父权限 id（树形结构预留）',
    sort        INT          COMMENT '排序号',
    status      TINYINT      NOT NULL COMMENT '状态：0禁用 / 1启用',
    remark      VARCHAR(255) COMMENT '备注',
    create_by   VARCHAR(64)  COMMENT '创建人',
    create_time DATETIME(3)  COMMENT '创建时间',
    update_by   VARCHAR(64)  COMMENT '更新人',
    update_time DATETIME(3)  COMMENT '更新时间',
    deleted     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0正常 / 1已删',
    version     INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_permission_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='权限表';

-- ----------------------------
-- 角色
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_role (
    id          BIGINT NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    code        VARCHAR(64)  NOT NULL COMMENT '角色编码（对外标识）',
    name        VARCHAR(64)  NOT NULL COMMENT '角色名称',
    remark      VARCHAR(255) COMMENT '备注',
    sort        INT          COMMENT '排序号',
    status      TINYINT      NOT NULL COMMENT '状态：0禁用 / 1启用',
    create_by   VARCHAR(64)  COMMENT '创建人',
    create_time DATETIME(3)  COMMENT '创建时间',
    update_by   VARCHAR(64)  COMMENT '更新人',
    update_time DATETIME(3)  COMMENT '更新时间',
    deleted     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    version     INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_role_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色表';

-- ----------------------------
-- 角色-权限关联
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_role_permission (
    id              BIGINT NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    role_id         BIGINT       NOT NULL COMMENT '角色 id',
    permission_id   BIGINT       NOT NULL COMMENT '权限 id',
    role_code       VARCHAR(64)  NOT NULL COMMENT '角色编码（冗余，便于查询）',
    permission_code VARCHAR(64)  NOT NULL COMMENT '权限编码（冗余，便于查询）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_role_permission (role_id, permission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色权限关联表';

-- ----------------------------
-- 用户
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_user (
    id          BIGINT NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    username    VARCHAR(64)  NOT NULL COMMENT '用户名（登录用）',
    password    VARCHAR(128) NOT NULL COMMENT 'BCrypt 加密密码',
    code        VARCHAR(36)  NOT NULL COMMENT '用户编码（对外标识）',
    nickname    VARCHAR(64)  COMMENT '昵称',
    avatar      VARCHAR(255) COMMENT '头像 URL',
    email       VARCHAR(128) COMMENT '邮箱',
    phone       VARCHAR(20)  COMMENT '手机号',
    gender      TINYINT      COMMENT '性别：0未知 / 1男 / 2女',
    remark      VARCHAR(255) COMMENT '备注',
    status      TINYINT      NOT NULL COMMENT '状态：0禁用 / 1启用',
    create_by   VARCHAR(64)  COMMENT '创建人',
    create_time DATETIME(3)  COMMENT '创建时间',
    update_by   VARCHAR(64)  COMMENT '更新人',
    update_time DATETIME(3)  COMMENT '更新时间',
    deleted     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    version     INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_user_code (code),
    UNIQUE KEY uk_sys_user_email (email),
    UNIQUE KEY uk_sys_user_phone (phone),
    UNIQUE KEY uk_sys_user_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- ----------------------------
-- 用户-角色关联
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_user_role (
    id          BIGINT NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    user_id     BIGINT       NOT NULL COMMENT '用户 id',
    role_id     BIGINT       NOT NULL COMMENT '角色 id',
    user_code   VARCHAR(36)  NOT NULL COMMENT '用户编码（冗余）',
    username    VARCHAR(64)  NOT NULL COMMENT '用户名（冗余）',
    role_code   VARCHAR(64)  NOT NULL COMMENT '角色编码（冗余）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_user_role (user_id, role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户角色关联表';

-- ============================================================
-- Game 游戏模块
-- ============================================================

-- ----------------------------
-- 玩家藏身处存档
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_game_hideout (
    id            BIGINT NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    user_id       BIGINT       NOT NULL COMMENT '关联 t_sys_user.id',
    rubles        BIGINT       NOT NULL DEFAULT 0 COMMENT '卢布',
    hideout_level INT          NOT NULL DEFAULT 1 COMMENT '藏身处整体等级',
    facility_levels TEXT       COMMENT '各设施等级 JSON',
    safe_box_size INT          NOT NULL DEFAULT 1 COMMENT '保险箱尺寸（格子数）',
    stash_items   TEXT         COMMENT '仓库物品 JSON',
    loadout_presets TEXT       COMMENT '装备预设 JSON',
    create_by     VARCHAR(64)  COMMENT '创建人',
    create_time   DATETIME(3)  COMMENT '创建时间',
    update_by     VARCHAR(64)  COMMENT '更新人',
    update_time   DATETIME(3)  COMMENT '更新时间',
    deleted       TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    version       INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    UNIQUE KEY uk_game_hideout_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='玩家藏身处存档表';

-- ----------------------------
-- 角色属性与技能
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_game_character (
    id               BIGINT NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    user_id          BIGINT       NOT NULL COMMENT '关联 t_sys_user.id',
    health_max       INT          NOT NULL DEFAULT 100 COMMENT '最大生命值',
    stamina_max      INT          NOT NULL DEFAULT 100 COMMENT '最大耐力值',
    carry_weight_max INT          NOT NULL DEFAULT 30 COMMENT '最大负重（kg）',
    skills           TEXT         COMMENT '技能经验 JSON',
    stats            TEXT         COMMENT '累计统计 JSON',
    create_by        VARCHAR(64)  COMMENT '创建人',
    create_time      DATETIME(3)  COMMENT '创建时间',
    update_by        VARCHAR(64)  COMMENT '更新人',
    update_time      DATETIME(3)  COMMENT '更新时间',
    deleted          TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    version          INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    UNIQUE KEY uk_game_character_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色属性与技能表';

-- ----------------------------
-- 战局日志
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_game_raid_log (
    id               BIGINT NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    user_id          BIGINT       NOT NULL COMMENT '关联 t_sys_user.id',
    raid_id          VARCHAR(64)  NOT NULL COMMENT '战局唯一ID（防重放）',
    map_id           VARCHAR(50)  COMMENT '地图模板ID',
    map_seed         VARCHAR(50)  COMMENT '地图种子',
    duration_seconds INT          COMMENT '持续时间（秒）',
    status           TINYINT      COMMENT '0=撤离 1=死亡 2=迷失',
    loot_value       BIGINT       COMMENT '带出物资总价值',
    kills_ai         INT          NOT NULL DEFAULT 0 COMMENT '击杀AI数',
    kills_player     INT          NOT NULL DEFAULT 0 COMMENT '击杀玩家数',
    loot_items       TEXT         COMMENT '带出物品 JSON',
    lost_items       TEXT         COMMENT '丢失物品 JSON',
    exp_gained       TEXT         COMMENT '获得经验 JSON',
    create_time      DATETIME(3)  COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_game_raid_log_raid (raid_id),
    KEY idx_game_raid_log_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='战局日志表';

-- ----------------------------
-- 商人商品（每日刷新）
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_game_trader_goods (
    id                  BIGINT NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    trader_id           VARCHAR(32)  NOT NULL COMMENT '商人ID',
    item_id             VARCHAR(64)  NOT NULL COMMENT '物品定义ID',
    price               BIGINT       NOT NULL COMMENT '价格',
    currency            VARCHAR(16)  NOT NULL DEFAULT 'rubles' COMMENT '货币类型',
    stock               INT          NOT NULL DEFAULT -1 COMMENT '库存：-1=无限',
    loyalty_level       INT          NOT NULL DEFAULT 1 COMMENT '所需好感度等级',
    barter_requirements TEXT         COMMENT '以物易物需求 JSON',
    reset_time          DATETIME(3)  COMMENT '下次刷新时间',
    create_time         DATETIME(3)  COMMENT '创建时间',
    update_time         DATETIME(3)  COMMENT '更新时间',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商人商品表';

-- ----------------------------
-- 商人任务定义
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_game_trader_quest (
    id                   BIGINT NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    trader_id            VARCHAR(32)  NOT NULL COMMENT '商人ID',
    code                 VARCHAR(64)  NOT NULL COMMENT '任务编码（对外标识）',
    title                VARCHAR(128) NOT NULL COMMENT '任务标题',
    description          TEXT         COMMENT '任务描述',
    objectives           TEXT         COMMENT '目标 JSON',
    rewards              TEXT         COMMENT '奖励 JSON',
    loyalty_level        INT          NOT NULL DEFAULT 1 COMMENT '解锁所需好感度',
    prerequisite_quest_id BIGINT      COMMENT '前置任务ID',
    sort_order           INT          NOT NULL DEFAULT 0 COMMENT '排序号',
    create_by            VARCHAR(64)  COMMENT '创建人',
    create_time          DATETIME(3)  COMMENT '创建时间',
    update_by            VARCHAR(64)  COMMENT '更新人',
    update_time          DATETIME(3)  COMMENT '更新时间',
    deleted              TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    version              INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    UNIQUE KEY uk_game_trader_quest_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商人任务定义表';

-- ----------------------------
-- 玩家任务进度
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_game_player_quest (
    id                  BIGINT NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    user_id             BIGINT       NOT NULL COMMENT '关联 t_sys_user.id',
    quest_id            BIGINT       NOT NULL COMMENT '关联 t_game_trader_quest.id',
    status              TINYINT      NOT NULL DEFAULT 0 COMMENT '0=未接 1=进行中 2=可提交 3=已完成',
    objectives_progress TEXT         COMMENT '各目标当前进度 JSON',
    complete_time       DATETIME(3)  COMMENT '完成时间',
    create_time         DATETIME(3)  COMMENT '创建时间',
    update_time         DATETIME(3)  COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_game_player_quest_user_quest (user_id, quest_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='玩家任务进度表';

-- ----------------------------
-- 配置表版本（热更新用）
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_game_config_version (
    id           BIGINT NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    config_name  VARCHAR(64)  NOT NULL COMMENT '配置名',
    version      VARCHAR(32)  NOT NULL COMMENT '版本号',
    content_hash VARCHAR(64)  COMMENT '内容SHA256',
    content      LONGTEXT     COMMENT '配置内容 JSON',
    create_time  DATETIME(3)  COMMENT '创建时间',
    update_time  DATETIME(3)  COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_game_config_name (config_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='配置表版本表';
