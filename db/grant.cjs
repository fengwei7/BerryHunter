const { DatabaseSync } = require('node:sqlite');
const db = new DatabaseSync('D:/Codes/box-box/fullstack-app/db/fullstack.db');
const u = db.prepare("SELECT id, code, username FROM t_sys_user WHERE username='uiadmin01'").get();
const r = db.prepare("SELECT id, code FROM t_sys_role WHERE code='admin'").get();
db.prepare('INSERT INTO t_sys_user_role (user_id, role_id, user_code, username, role_code) VALUES (?, ?, ?, ?, ?)')
    .run(u.id, r.id, u.code, u.username, r.code);
console.log('OK: admin granted to uiadmin01');
db.close();