-- ============================================================
-- Fullstack App 全量建表脚本（MySQL 8 / utf8mb4）
-- 表名统一 t_ 前缀；对外以 code 标识，自增 id 仅内部关联使用
-- 应用侧 ID 生成（JsSafeIdGenerator），AUTO_INCREMENT 仅作兜底
-- 预留列与 SQLite 版保持一致：visibility/announcement/muted_until/
--   mentioned_user_ids/storage_type/storage_key
-- ============================================================

CREATE DATABASE IF NOT EXISTS fullstack_db DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE fullstack_db;

-- ----------------------------
-- 权限
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_permission (
    id BIGINT NOT NULL AUTO_INCREMENT,
    create_by VARCHAR(64),
    create_time DATETIME(3),
    deleted TINYINT NOT NULL DEFAULT 0,
    update_by VARCHAR(64),
    update_time DATETIME(3),
    version INT NOT NULL DEFAULT 1,
    code VARCHAR(64) NOT NULL,
    name VARCHAR(64) NOT NULL,
    type VARCHAR(16) NOT NULL,
    parent_id BIGINT,
    sort INT,
    status TINYINT NOT NULL,
    remark VARCHAR(255),
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_permission_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- 角色
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_role (
    id BIGINT NOT NULL AUTO_INCREMENT,
    create_by VARCHAR(64),
    create_time DATETIME(3),
    deleted TINYINT NOT NULL DEFAULT 0,
    update_by VARCHAR(64),
    update_time DATETIME(3),
    version INT NOT NULL DEFAULT 1,
    code VARCHAR(64) NOT NULL,
    name VARCHAR(64) NOT NULL,
    remark VARCHAR(255),
    sort INT,
    status TINYINT NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_role_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- 角色-权限关联
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_role_permission (
    id BIGINT NOT NULL AUTO_INCREMENT,
    role_id BIGINT NOT NULL,
    permission_id BIGINT NOT NULL,
    role_code VARCHAR(64) NOT NULL,
    permission_code VARCHAR(64) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_role_permission (role_id, permission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- 用户
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_user (
    id BIGINT NOT NULL AUTO_INCREMENT,
    create_by VARCHAR(64),
    create_time DATETIME(3),
    deleted TINYINT NOT NULL DEFAULT 0,
    update_by VARCHAR(64),
    update_time DATETIME(3),
    version INT NOT NULL DEFAULT 1,
    avatar VARCHAR(255),
    code VARCHAR(36) NOT NULL,
    email VARCHAR(128),
    gender TINYINT,
    nickname VARCHAR(64),
    password VARCHAR(128) NOT NULL,
    phone VARCHAR(20),
    remark VARCHAR(255),
    status TINYINT NOT NULL,
    username VARCHAR(64) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_user_code (code),
    UNIQUE KEY uk_sys_user_email (email),
    UNIQUE KEY uk_sys_user_phone (phone),
    UNIQUE KEY uk_sys_user_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- 用户-角色关联
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_user_role (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    user_code VARCHAR(36) NOT NULL,
    username VARCHAR(64) NOT NULL,
    role_code VARCHAR(64) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_user_role (user_id, role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- 通用文件
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_file (
    id BIGINT NOT NULL AUTO_INCREMENT,
    create_by VARCHAR(64),
    create_time DATETIME(3),
    deleted TINYINT NOT NULL DEFAULT 0,
    update_by VARCHAR(64),
    update_time DATETIME(3),
    version INT NOT NULL DEFAULT 1,
    code VARCHAR(36) NOT NULL,
    uploader_id BIGINT NOT NULL,
    original_name VARCHAR(255),
    storage_type VARCHAR(16) NOT NULL DEFAULT 'local',
    storage_key VARCHAR(255) NOT NULL,
    url VARCHAR(512) NOT NULL,
    size BIGINT NOT NULL,
    mime_type VARCHAR(64),
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_file_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- 会话
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_chat_conversation (
    id BIGINT NOT NULL AUTO_INCREMENT,
    create_by VARCHAR(64),
    create_time DATETIME(3),
    deleted TINYINT NOT NULL DEFAULT 0,
    update_by VARCHAR(64),
    update_time DATETIME(3),
    version INT NOT NULL DEFAULT 1,
    code VARCHAR(36) NOT NULL,
    type TINYINT NOT NULL,
    single_key VARCHAR(64),
    name VARCHAR(50),
    description VARCHAR(200),
    owner_id BIGINT,
    last_seq BIGINT NOT NULL DEFAULT 0,
    last_message_id BIGINT,
    visibility TINYINT NOT NULL DEFAULT 0,
    announcement TEXT,
    PRIMARY KEY (id),
    UNIQUE KEY uk_chat_conv_code (code),
    UNIQUE KEY uk_chat_conv_single_key (single_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- 消息
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_chat_message (
    id BIGINT NOT NULL AUTO_INCREMENT,
    create_by VARCHAR(64),
    create_time DATETIME(3),
    deleted TINYINT NOT NULL DEFAULT 0,
    update_by VARCHAR(64),
    update_time DATETIME(3),
    version INT NOT NULL DEFAULT 1,
    code VARCHAR(36) NOT NULL,
    conversation_id BIGINT NOT NULL,
    seq BIGINT NOT NULL,
    sender_id BIGINT NOT NULL,
    client_msg_id VARCHAR(64) NOT NULL,
    content_type TINYINT NOT NULL,
    content TEXT,
    status TINYINT NOT NULL DEFAULT 0,
    recall_time DATETIME(3),
    mentioned_user_ids TEXT,
    PRIMARY KEY (id),
    UNIQUE KEY uk_chat_msg_code (code),
    UNIQUE KEY uk_chat_msg_conv_seq (conversation_id, seq),
    UNIQUE KEY uk_chat_msg_client (conversation_id, sender_id, client_msg_id),
    KEY idx_chat_msg_recall (conversation_id, status, recall_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ----------------------------
-- 会话成员
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_chat_conversation_member (
    id BIGINT NOT NULL AUTO_INCREMENT,
    create_by VARCHAR(64),
    create_time DATETIME(3),
    deleted TINYINT NOT NULL DEFAULT 0,
    update_by VARCHAR(64),
    update_time DATETIME(3),
    version INT NOT NULL DEFAULT 1,
    conversation_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    role TINYINT NOT NULL DEFAULT 0,
    last_read_seq BIGINT NOT NULL DEFAULT 0,
    muted_until DATETIME(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_chat_member_conv_user (conversation_id, user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;