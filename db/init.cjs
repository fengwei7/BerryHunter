// 全量初始化/迁移：node --experimental-sqlite db/init.cjs
// 1) 旧 system 表 sys_* 重命名为 t_sys_*（保留数据）
// 2) 旧 chat_* 与 sys_file 重建（加 code 列，测试数据可弃）
// 3) 应用 system_scheme.sql + chat-schema.sql（CREATE IF NOT EXISTS，新库直接建表）
const { DatabaseSync } = require('node:sqlite');
const fs = require('node:fs');
const path = require('node:path');

const db = new DatabaseSync(path.join(__dirname, 'fullstack.db'));

const exists = (name) =>
    db.prepare("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?").get(name) != null;

// 1) system 表重命名（保留用户/角色/权限数据）
const renames = [
    ['sys_user', 't_sys_user'],
    ['sys_role', 't_sys_role'],
    ['sys_permission', 't_sys_permission'],
    ['sys_user_role', 't_sys_user_role'],
    ['sys_role_permission', 't_sys_role_permission'],
];
for (const [oldName, newName] of renames) {
    if (exists(oldName) && !exists(newName)) {
        db.exec(`ALTER TABLE ${oldName} RENAME TO ${newName}`);
        console.log(`renamed ${oldName} -> ${newName}`);
    }
}

// 2) 重建带 code 的表（旧表无 code 列，测试数据可弃）
for (const t of ['sys_file', 'chat_file', 'chat_conversation', 'chat_message', 'chat_conversation_member']) {
    if (exists(t)) {
        db.exec(`DROP TABLE ${t}`);
        console.log(`dropped legacy ${t}`);
    }
}

// 3) 应用 schema
for (const file of ['system_scheme.sql', 'chat-schema.sql']) {
    db.exec(fs.readFileSync(path.join(__dirname, file), 'utf8'));
}

// 验证表与唯一索引确实落库
const tables = db
    .prepare("SELECT name FROM sqlite_master WHERE type='table' AND name LIKE 't_%' ORDER BY name")
    .all();
console.log('tables:', tables.map((t) => t.name).join(', '));
const indexes = db
    .prepare("SELECT name, tbl_name FROM sqlite_master WHERE type='index' AND tbl_name LIKE 't_chat%' ORDER BY name")
    .all();
for (const idx of indexes) console.log('index:', idx.name, '->', idx.tbl_name);
db.close();
console.log('OK: schema initialized');