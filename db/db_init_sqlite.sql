-- System 模块表结构（SQLite 版），表名统一 t_ 前缀
-- 对外以 code 标识（user/role/permission/file），自增 id 仅内部关联使用
-- UNIQUE 约束全部 CREATE TABLE 内联（SQLite 不支持后补约束）

-- ----------------------------
-- 权限
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_permission (
    id integer primary key,
    create_by text,
    create_time text,
    deleted integer not null default 0,
    update_by text,
    update_time text,
    version integer not null default 1,
    code text not null unique,
    name text not null,
    type text not null,
    parent_id integer,
    sort integer,
    status integer not null,
    remark text
);

-- ----------------------------
-- 角色
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_role (
    id integer primary key,
    create_by text,
    create_time text,
    deleted integer not null default 0,
    update_by text,
    update_time text,
    version integer not null default 1,
    code text not null unique,
    name text not null,
    remark text,
    sort integer,
    status integer not null
);

-- ----------------------------
-- 角色-权限关联
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_role_permission (
    id integer primary key,
    role_id integer not null,
    permission_id integer not null,
    role_code text not null,
    permission_code text not null,
    constraint uk_sys_role_permission unique (role_id, permission_id)
);

-- ----------------------------
-- 用户
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_user (
    id integer primary key,
    create_by text,
    create_time text,
    deleted integer not null default 0,
    update_by text,
    update_time text,
    version integer not null default 1,
    avatar text,
    code text not null unique,
    email text unique,
    gender integer,
    nickname text,
    password text not null,
    phone text unique,
    remark text,
    status integer not null,
    username text not null unique
);

-- ----------------------------
-- 用户-角色关联
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_user_role (
    id integer primary key,
    user_id integer not null,
    role_id integer not null,
    user_code text not null,
    username text not null,
    role_code text not null,
    constraint uk_sys_user_role unique (user_id, role_id)
);

-- ----------------------------
-- 通用文件（chat 图片消息等业务共用）
-- storage_type/storage_key 为 OSS 迁移预留：url 是可重算的派生值
-- ----------------------------
CREATE TABLE IF NOT EXISTS t_sys_file (
    id integer primary key,
    create_by text,
    create_time text,
    deleted integer not null default 0,
    update_by text,
    update_time text,
    version integer not null default 1,
    code text not null unique,
    uploader_id integer not null,
    original_name text,
    storage_type text not null default 'local',
    storage_key text not null,
    url text not null,
    size integer not null,
    mime_type text
);

-- Chat IM 模块表结构（SQLite 版），表名统一 t_ 前缀
-- 注意：UNIQUE 约束全部 CREATE TABLE 内联（SQLite 不支持后补约束）
-- 对外以 code（UUID）标识，自增 id 仅内部关联使用
-- 预留列（visibility/announcement/muted_until/mentioned_user_ids）本期不写不读，
-- 但必须同步出现在 db_init_mysql.sql 中

CREATE TABLE IF NOT EXISTS t_chat_conversation (
    id integer primary key,
    create_by text,
    create_time text,
    deleted integer not null default 0,
    update_by text,
    update_time text,
    version integer not null default 1,
    code text not null unique,
    type integer not null,
    single_key text unique,
    name text,
    description text,
    owner_id integer,
    last_seq integer not null default 0,
    last_message_id integer,
    visibility integer not null default 0,
    announcement text
);

CREATE TABLE IF NOT EXISTS t_chat_message (
    id integer primary key,
    create_by text,
    create_time text,
    deleted integer not null default 0,
    update_by text,
    update_time text,
    version integer not null default 1,
    code text not null unique,
    conversation_id integer not null,
    seq integer not null,
    sender_id integer not null,
    client_msg_id text not null,
    content_type integer not null,
    content text,
    status integer not null default 0,
    recall_time text,
    mentioned_user_ids text,
    constraint uk_chat_msg_conv_seq unique (conversation_id, seq),
    constraint uk_chat_msg_client unique (conversation_id, sender_id, client_msg_id)
);

CREATE INDEX IF NOT EXISTS idx_chat_msg_conv_seq ON t_chat_message (conversation_id, seq);
CREATE INDEX IF NOT EXISTS idx_chat_msg_recall ON t_chat_message (conversation_id, status, recall_time);

CREATE TABLE IF NOT EXISTS t_chat_conversation_member (
    id integer primary key,
    create_by text,
    create_time text,
    deleted integer not null default 0,
    update_by text,
    update_time text,
    version integer not null default 1,
    conversation_id integer not null,
    user_id integer not null,
    role integer not null default 0,
    last_read_seq integer not null default 0,
    muted_until text,
    constraint uk_chat_member_conv_user unique (conversation_id, user_id)
);