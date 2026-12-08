// Chat IM E2E (code-based): node http/chat-e2e.mjs [baseUrl]
// Requires Node >= 22 (global fetch + WebSocket). Backend must be running.
const BASE = process.argv[2] || 'http://localhost:8081';

let passed = 0;
let failed = 0;
function ok(name, cond, extra) {
  if (cond) {
    passed++;
    console.log(`  PASS ${name}`);
  } else {
    failed++;
    console.log(`  FAIL ${name}${extra ? ' | ' + JSON.stringify(extra) : ''}`);
  }
}

async function api(method, path, token, body) {
  const res = await fetch(BASE + path, {
    method,
    headers: {
      ...(token ? { token } : {}),
      ...(body !== undefined ? { 'Content-Type': 'application/json' } : {}),
    },
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });
  return res.json();
}

async function login(username, password) {
  const r = await api('POST', '/api/auth/login', null, { username, password });
  if (r.code !== 200) throw new Error(`login ${username} failed: ${r.message}`);
  return { token: r.data, username };
}

// self-contained: register fresh users each run
async function freshUser(prefix) {
  const username = `${prefix}_${Math.random().toString(36).slice(2, 8)}`;
  const password = 'pass123456';
  const reg = await api('POST', '/api/auth/register', null, { username, password, nickname: username });
  if (reg.code !== 200) throw new Error(`register ${username} failed: ${reg.message}`);
  return login(username, password);
}

// user/search excludes self, so resolve code via another user's token
async function resolveCode(user, otherToken) {
  const search = await api('GET', `/api/chat/user/search?keyword=${user.username}`, otherToken);
  const hit = search.data.find((u) => u.username === user.username);
  if (!hit) throw new Error(`cannot resolve code for ${user.username}`);
  user.code = hit.code;
}

class WsClient {
  constructor(label) {
    this.label = label;
    this.frames = [];
    this.waiters = [];
  }
  connect(token) {
    return new Promise((resolve, reject) => {
      const url = BASE.replace('http', 'ws') + '/ws/chat?token=' + token;
      this.ws = new WebSocket(url);
      this.ws.onopen = () => resolve();
      this.ws.onerror = () => reject(new Error(`${this.label} ws error`));
      this.ws.onmessage = (ev) => {
        const frame = JSON.parse(ev.data);
        this.frames.push(frame);
        this.waiters = this.waiters.filter((w) => {
          if (w.pred(frame)) {
            w.resolve(frame);
            return false;
          }
          return true;
        });
      };
    });
  }
  send(type, data) {
    this.ws.send(JSON.stringify({ type, data }));
  }
  waitFor(type, pred = () => true, timeout = 5000) {
    const hit = this.frames.find((f) => f.type === type && pred(f));
    if (hit) return Promise.resolve(hit);
    return new Promise((resolve, reject) => {
      const timer = setTimeout(() => reject(new Error(`${this.label} timeout waiting ${type}`)), timeout);
      this.waiters.push({
        pred: (f) => f.type === type && pred(f),
        resolve: (f) => {
          clearTimeout(timer);
          resolve(f);
        },
      });
    });
  }
  close() {
    try {
      this.ws.close();
    } catch {}
  }
}

const uuid = () => crypto.randomUUID();

async function main() {
  console.log(`E2E against ${BASE}`);
  const A = await freshUser('e2ea');
  const B = await freshUser('e2eb');
  const C = await freshUser('e2ec');
  await resolveCode(A, B.token);
  await resolveCode(B, A.token);
  await resolveCode(C, A.token);
  console.log(`users: A=${A.code} B=${B.code} C=${C.code}`);

  // ---- single conversation ----
  console.log('[single]');
  const s1 = await api('POST', '/api/chat/conversation/single', A.token, { targetUserCode: B.code });
  ok('create single', s1.code === 200, s1);
  const convCode = s1.data.code;
  const s2 = await api('POST', '/api/chat/conversation/single', B.token, { targetUserCode: A.code });
  ok('single idempotent (reverse direction)', s2.code === 200 && s2.data.code === convCode, s2);

  const wsA = new WsClient('A');
  const wsB = new WsClient('B');
  await wsA.connect(A.token);
  await wsB.connect(B.token);
  wsA.send('ping', {});
  await wsA.waitFor('pong');
  ok('heartbeat ping/pong', true);

  let rejected = false;
  try {
    const bad = new WsClient('bad');
    await bad.connect('invalid-token-xxx');
    await new Promise((r) => setTimeout(r, 300));
    rejected = bad.ws.readyState !== 1;
    bad.close();
  } catch {
    rejected = true;
  }
  ok('handshake rejects invalid token', rejected);

  const cmid = uuid();
  wsA.send('msg.send', { conversationCode: convCode, clientMsgId: cmid, contentType: 1, content: 'hello ws' });
  const ack = await wsA.waitFor('msg.ack', (f) => f.data.clientMsgId === cmid);
  ok('ws send ack', typeof ack.data.messageCode === 'string' && ack.data.messageCode.length > 0, ack);
  const newB = await wsB.waitFor('msg.new', (f) => f.data.clientMsgId === cmid);
  ok('peer receives msg.new', newB.data.content === 'hello ws', newB);
  const seq1 = newB.data.seq;

  const dupHttp = await api('POST', '/api/chat/message', A.token, {
    conversationCode: convCode, clientMsgId: cmid, contentType: 1, content: 'hello ws',
  });
  ok('duplicate clientMsgId idempotent', dupHttp.code === 200 && dupHttp.data.code === ack.data.messageCode, dupHttp);

  const readR = await api('POST', `/api/chat/conversation/${convCode}/read`, B.token, { readSeq: seq1 });
  ok('read report http', readR.code === 200, readR);
  const readUpd = await wsA.waitFor('read.update', (f) => f.data.conversationCode === convCode && f.data.userCode === B.code);
  ok('peer receives read.update', readUpd.data.readSeq === seq1, readUpd);

  wsA.send('msg.recall', { conversationCode: convCode, messageCode: ack.data.messageCode });
  const recalled = await wsB.waitFor('msg.recalled', (f) => f.data.messageCode === ack.data.messageCode);
  ok('peer receives msg.recalled', recalled.data.seq === seq1, recalled);
  const afterRecall = await api('GET', `/api/chat/conversation/${convCode}/messages`, B.token);
  const recalledMsg = afterRecall.data.find((m) => m.code === ack.data.messageCode);
  ok('recalled message content cleared', recalledMsg && recalledMsg.status === 1 && recalledMsg.content === null, recalledMsg);

  wsB.close();
  await new Promise((r) => setTimeout(r, 300));
  const offlineMsg = await api('POST', '/api/chat/message', A.token, {
    conversationCode: convCode, clientMsgId: uuid(), contentType: 1, content: 'offline msg',
  });
  ok('http fallback send', offlineMsg.code === 200, offlineMsg);
  const wsB2 = new WsClient('B2');
  await wsB2.connect(B.token);
  const catchUp = await api('GET', `/api/chat/conversation/${convCode}/messages?afterSeq=${seq1}&limit=100`, B.token);
  ok('offline catch-up via afterSeq', catchUp.data.some((m) => m.code === offlineMsg.data.code), catchUp);
  const recalledList = await api('GET', `/api/chat/conversation/${convCode}/recalled?since=2026-01-01T00:00:00`, B.token);
  ok('recalled compensation list', recalledList.data.includes(ack.data.messageCode), recalledList);

  const forbidden = await api('GET', `/api/chat/conversation/${convCode}/messages`, C.token);
  ok('non-member 403', forbidden.code === 403, forbidden);

  // ---- group ----
  console.log('[group]');
  const g = await api('POST', '/api/chat/conversation/group', A.token, { name: 'e2e group', memberCodes: [B.code, C.code] });
  ok('create group', g.code === 200, g);
  const gcode = g.data.code;
  const wsC = new WsClient('C');
  await wsC.connect(C.token);
  const members = await api('GET', `/api/chat/conversation/${gcode}/members`, A.token);
  ok('group has 3 members', members.data.length === 3, members);
  const gMsgs = await api('GET', `/api/chat/conversation/${gcode}/messages`, B.token);
  ok('create tip message', gMsgs.data.some((m) => m.contentType === 3), gMsgs);

  const cSend = await api('POST', '/api/chat/message', C.token, {
    conversationCode: gcode, clientMsgId: uuid(), contentType: 1, content: 'member speak',
  });
  ok('group member can send', cSend.code === 200, cSend);

  const grant = await api('PUT', `/api/chat/conversation/${gcode}/admin`, A.token, { userCode: B.code, grant: true });
  ok('owner grants admin', grant.code === 200, grant);
  const kick = await api('DELETE', `/api/chat/conversation/${gcode}/members/${C.code}`, B.token);
  ok('admin kicks member', kick.code === 200, kick);
  await wsC.waitFor('conv.removed', (f) => f.data.conversationCode === gcode);
  ok('kicked user receives conv.removed', true);
  const kickedSend = await api('POST', '/api/chat/message', C.token, {
    conversationCode: gcode, clientMsgId: uuid(), contentType: 1, content: 'should fail',
  });
  ok('kicked user cannot send', kickedSend.code === 403, kickedSend);

  const rename = await api('PUT', `/api/chat/conversation/${gcode}`, A.token, { name: 'e2e group renamed' });
  ok('rename group', rename.code === 200 && rename.data.name === 'e2e group renamed', rename);
  const quit = await api('POST', `/api/chat/conversation/${gcode}/quit`, B.token);
  ok('member quits', quit.code === 200, quit);
  const ownerQuit = await api('POST', `/api/chat/conversation/${gcode}/quit`, A.token);
  ok('owner cannot quit', ownerQuit.code === 400, ownerQuit);
  const dissolve = await api('DELETE', `/api/chat/conversation/${gcode}`, A.token);
  ok('owner dissolves', dissolve.code === 200, dissolve);
  const afterDissolve = await api('GET', `/api/chat/conversation/${gcode}/messages`, A.token);
  ok('dissolved conv inaccessible', afterDissolve.code === 404, afterDissolve);

  // ---- channel ----
  console.log('[channel]');
  const ch = await api('POST', '/api/chat/conversation/channel', A.token, { name: 'e2e channel', description: 'broadcast' });
  ok('create channel', ch.code === 200, ch);
  const chcode = ch.data.code;
  const search = await api('GET', '/api/chat/channel/search?keyword=e2e', B.token);
  ok('channel search', search.data.some((c) => c.code === chcode && c.subscribed === false), search);
  const sub = await api('POST', `/api/chat/conversation/${chcode}/subscribe`, B.token);
  ok('subscribe channel', sub.code === 200, sub);
  const subSend = await api('POST', '/api/chat/message', B.token, {
    conversationCode: chcode, clientMsgId: uuid(), contentType: 1, content: 'subscriber speak',
  });
  ok('subscriber cannot publish (403)', subSend.code === 403, subSend);
  const broadcast = await api('POST', '/api/chat/message', A.token, {
    conversationCode: chcode, clientMsgId: uuid(), contentType: 1, content: 'broadcast hello',
  });
  ok('owner publishes', broadcast.code === 200, broadcast);
  const bGot = await wsB2.waitFor('msg.new', (f) => f.data.conversationCode === chcode);
  ok('subscriber receives broadcast', bGot.data.content === 'broadcast hello', bGot);
  const nonSub = await api('GET', `/api/chat/conversation/${chcode}/messages`, C.token);
  ok('non-subscriber 403', nonSub.code === 403, nonSub);

  // ---- image ----
  console.log('[image]');
  const pngBase64 =
    'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==';
  const pngBytes = Buffer.from(pngBase64, 'base64');
  const form = new FormData();
  form.append('file', new Blob([pngBytes], { type: 'image/png' }), 'pixel.png');
  const upRes = await fetch(BASE + '/api/file', { method: 'POST', headers: { token: A.token }, body: form });
  const up = await upRes.json();
  ok('image upload', up.code === 200 && typeof up.data.fileCode === 'string' && up.data.width === 1, up);
  const imgContent = JSON.stringify({ fileCode: up.data.fileCode, width: 1, height: 1, size: pngBytes.length });
  const imgMsg = await api('POST', '/api/chat/message', A.token, {
    conversationCode: convCode, clientMsgId: uuid(), contentType: 2, content: imgContent,
  });
  ok('image message send', imgMsg.code === 200, imgMsg);
  const imgParsed = JSON.parse(imgMsg.data.content);
  ok('image content url injected', imgParsed.url === up.data.url, imgParsed);
  const fileRes = await fetch(BASE + up.data.url);
  ok('static file served without token', fileRes.status === 200 && fileRes.headers.get('content-type')?.includes('image/png'), {
    status: fileRes.status,
  });
  const bImg = await wsB2.waitFor('msg.new', (f) => f.data.code === imgMsg.data.code);
  ok('peer receives image with url', JSON.parse(bImg.data.content).url === up.data.url, bImg);

  const steal = await api('POST', '/api/chat/message', B.token, {
    conversationCode: convCode, clientMsgId: uuid(), contentType: 2, content: imgContent,
  });
  ok('cannot reference others file', steal.code === 403, steal);

  // ---- conversation list & unread ----
  console.log('[list/unread]');
  const listB = await api('GET', '/api/chat/conversation', B.token);
  ok('list contains single + channel', listB.data.some((c) => c.code === convCode) && listB.data.some((c) => c.code === chcode), listB);
  const singleItem = listB.data.find((c) => c.code === convCode);
  ok('unread > 0 before read', singleItem.unreadCount > 0, singleItem);
  await api('POST', `/api/chat/conversation/${convCode}/read`, B.token, { readSeq: singleItem.lastSeq });
  const listB2 = await api('GET', '/api/chat/conversation', B.token);
  ok('unread = 0 after read', listB2.data.find((c) => c.code === convCode).unreadCount === 0, listB2);

  wsA.close();
  wsB2.close();
  wsC.close();
  console.log(`\nRESULT: ${passed} passed, ${failed} failed`);
  process.exit(failed > 0 ? 1 : 0);
}

main().catch((e) => {
  console.error('E2E aborted:', e.message);
  process.exit(1);
});