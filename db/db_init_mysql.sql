-- ============================================================
-- Fullstack App 全量建表脚本（MySQL 8 / utf8mb4）
-- 表名统一 t_ 前缀；对外以 code 标识，自增 id 仅内部关联使用
-- 应用侧 ID 生成（JsSafeIdGenerator），AUTO_INCREMENT 仅作兜底
-- 预留列与 SQLite 版保持一致：visibility / announcement / muted_until / mentioned_user_ids
-- ============================================================

CREATE DATABASE IF NOT EXISTS fullstack_db DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE fullstack_db;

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

-- ----------------------------
-- 通用文件（chat 图片消息等业务共用）
-- storage_type / storage_key 为 OSS 迁移预留：url 是可重算的派生值
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_file (
    id            BIGINT NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    code          VARCHAR(36)  NOT NULL COMMENT '文件编码（对外标识）',
    uploader_id   BIGINT       NOT NULL COMMENT '上传者用户 id',
    original_name VARCHAR(255) COMMENT '原始文件名',
    storage_type  VARCHAR(16)  NOT NULL DEFAULT 'local' COMMENT '存储类型：local / oss',
    storage_key   VARCHAR(255) NOT NULL COMMENT '存储路径/Key',
    url           VARCHAR(512) NOT NULL COMMENT '访问 URL',
    size          BIGINT       NOT NULL COMMENT '文件大小（字节）',
    mime_type     VARCHAR(64)  COMMENT 'MIME 类型',
    create_by     VARCHAR(64)  COMMENT '创建人',
    create_time   DATETIME(3)  COMMENT '创建时间',
    update_by     VARCHAR(64)  COMMENT '更新人',
    update_time   DATETIME(3)  COMMENT '更新时间',
    deleted       TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    version       INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_file_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文件表';

-- ----------------------------
-- 会话（单聊 / 群聊 / 频道）
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_chat_conversation (
    id              BIGINT NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    code            VARCHAR(36)  NOT NULL COMMENT '会话编码（对外标识）',
    type            TINYINT      NOT NULL COMMENT '类型：1单聊 / 2群聊 / 3频道',
    single_key      VARCHAR(64)  COMMENT '单聊唯一键（userA_userB 排序拼接）',
    name            VARCHAR(50)  COMMENT '会话名称',
    description     VARCHAR(200) COMMENT '会话描述',
    owner_id        BIGINT       COMMENT '群主/频道主用户 id',
    last_seq        BIGINT       NOT NULL DEFAULT 0 COMMENT '当前最大消息序号',
    last_message_id BIGINT       COMMENT '最后一条消息 id',
    visibility      TINYINT      NOT NULL DEFAULT 0 COMMENT '可见性：0公开 / 1私有（预留）',
    announcement    TEXT         COMMENT '群公告（预留）',
    create_by       VARCHAR(64)  COMMENT '创建人',
    create_time     DATETIME(3)  COMMENT '创建时间',
    update_by       VARCHAR(64)  COMMENT '更新人',
    update_time     DATETIME(3)  COMMENT '更新时间',
    deleted         TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    version         INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    UNIQUE KEY uk_chat_conv_code (code),
    UNIQUE KEY uk_chat_conv_single_key (single_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会话表';

-- ----------------------------
-- 消息
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_chat_message (
    id                  BIGINT NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    code                VARCHAR(36)  NOT NULL COMMENT '消息编码（对外标识）',
    conversation_id     BIGINT       NOT NULL COMMENT '所属会话 id',
    seq                 BIGINT       NOT NULL COMMENT '会话内序号（连续递增）',
    sender_id           BIGINT       NOT NULL COMMENT '发送者用户 id',
    client_msg_id       VARCHAR(64)  NOT NULL COMMENT '客户端消息 id（幂等去重）',
    content_type        TINYINT      NOT NULL COMMENT '内容类型：1文本 / 2图片 / 3系统提示',
    content             TEXT         COMMENT '消息内容（图片时为 JSON）',
    status              TINYINT      NOT NULL DEFAULT 0 COMMENT '状态：0正常 / 1已撤回',
    recall_time         DATETIME(3)  COMMENT '撤回时间',
    mentioned_user_ids  TEXT         COMMENT '@用户 id 列表（预留）',
    create_by           VARCHAR(64)  COMMENT '创建人',
    create_time         DATETIME(3)  COMMENT '创建时间',
    update_by           VARCHAR(64)  COMMENT '更新人',
    update_time         DATETIME(3)  COMMENT '更新时间',
    deleted             TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    version             INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    UNIQUE KEY uk_chat_msg_code (code),
    UNIQUE KEY uk_chat_msg_conv_seq (conversation_id, seq),
    UNIQUE KEY uk_chat_msg_client (conversation_id, sender_id, client_msg_id),
    KEY idx_chat_msg_recall (conversation_id, status, recall_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='消息表';

-- ----------------------------
-- 会话成员
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_chat_conversation_member (
    id              BIGINT NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    conversation_id BIGINT       NOT NULL COMMENT '会话 id',
    user_id         BIGINT       NOT NULL COMMENT '用户 id',
    role            TINYINT      NOT NULL DEFAULT 0 COMMENT '角色：0成员 / 1管理员 / 2群主',
    last_read_seq   BIGINT       NOT NULL DEFAULT 0 COMMENT '已读消息序号',
    muted_until     DATETIME(3)  COMMENT '禁言截止时间（预留）',
    create_by       VARCHAR(64)  COMMENT '创建人',
    create_time     DATETIME(3)  COMMENT '创建时间',
    update_by       VARCHAR(64)  COMMENT '更新人',
    update_time     DATETIME(3)  COMMENT '更新时间',
    deleted         TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    version         INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    UNIQUE KEY uk_chat_member_conv_user (conversation_id, user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会话成员表';
