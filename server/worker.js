// Visudo server: a Cloudflare Worker with one D1 database bound as DB and two Durable Object classes bound as
// WORLDS and ROOMS.
// How to set it up: docs/VISUDO-SERVER.md
//
// It keeps a name, a skin and a Minecraft name. No e-mail, password or Microsoft token ever comes here. An account is
// opened with a random key, and only the key's hash is stored. A skin is shown to others only for a Minecraft name that
// Mojang has confirmed, so nobody can dress somebody else.
//
// It keeps shared rooms too: a world that no single player owns. Whoever comes first gets the files and opens the world,
// the others join, and when that player leaves the files come back here for the next one. No game runs on this server.
//
// It also brings worlds opened to LAN to friends far away: it passes the game's bytes on and looks at none of them.
// Who may join is decided by the game itself, which asks Mojang about every player.

const TABLES = [
  `CREATE TABLE IF NOT EXISTS accounts (key TEXT PRIMARY KEY, name TEXT NOT NULL COLLATE NOCASE UNIQUE,
    skin TEXT, model TEXT NOT NULL DEFAULT 'default', minecraft TEXT COLLATE NOCASE UNIQUE,
    word TEXT, word_at INTEGER, created INTEGER NOT NULL)`,
  'CREATE INDEX IF NOT EXISTS accounts_skin ON accounts (skin)',
  'CREATE TABLE IF NOT EXISTS skins (hash TEXT PRIMARY KEY, png BLOB NOT NULL)',
  `CREATE TABLE IF NOT EXISTS worlds (id TEXT PRIMARY KEY, owner TEXT NOT NULL UNIQUE, player TEXT NOT NULL, name TEXT NOT NULL,
    version TEXT NOT NULL, open INTEGER NOT NULL, players INTEGER NOT NULL, seen INTEGER NOT NULL)`,
  'CREATE TABLE IF NOT EXISTS limits (id TEXT PRIMARY KEY, used INTEGER NOT NULL, until INTEGER NOT NULL)',
];
const NAME = /^[A-Za-z0-9_]{3,16}$/;
const MAX_SKIN = 64 * 1024;
const HOUR = 3600;
/** A world that has not called for so long is gone. */
const SILENCE = 90;
const MOST_GUESTS = 10;
const MOST_MESSAGE = 256 * 1024;
/** Rooms: files travel in packed pieces, each named after the SHA-256 of what is in it. */
const MOST_PIECE = 1100 * 1024;
const MOST_PIECES = 400;
const MOST_FILES = 6000;
const MOST_LIST = 1800 * 1024;
/** Only what the game itself writes into a world. No data packs: they would run commands on somebody else's device. */
const FILE = /^(?!datapacks\/)(?:[A-Za-z0-9_-][A-Za-z0-9._-]{0,80}\/){0,8}[A-Za-z0-9_-][A-Za-z0-9._-]{0,80}\.(?:dat|mca|mcc|json|png|nbt)$/;
/** How long a player may take to open the world, and to send it back after leaving. */
const OPENING = 900;
const SAVING = 240;
const LETTERS = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';

/** An answer that is the caller's fault; the launcher shows its text to the player as it is. */
class Refused extends Error {
  constructor(status, text) {
    super(text);
    this.status = status;
  }
}

let tables;

export default {
  async fetch(request, env) {
    try {
      tables ??= env.DB.batch(TABLES.map((sql) => env.DB.prepare(sql)));
      await tables;
      return await route(request, env);
    } catch (e) {
      if (e instanceof Refused) {
        return json({ error: e.message }, e.status);
      }
      tables = undefined;
      console.error(e.stack ?? String(e));
      return json({ error: "Serverda xato. Birozdan keyin qayta urinib ko'ring." }, 500);
    }
  },
};

async function route(request, env) {
  const url = new URL(request.url);
  const texture = url.pathname.match(/^\/csl\/textures\/([0-9a-f]{64})$/);
  const world = url.pathname.match(/^\/v1\/worlds\/([A-Z0-9]{8})$/);
  const join = url.pathname.match(/^\/v1\/worlds\/([A-Z0-9]{8})\/join$/);
  const room = url.pathname.match(/^\/v1\/rooms\/([A-Z0-9]{8})(?:\/(enter|leave|have|save)|\/pieces\/([0-9a-f]{64}))?$/);
  const player = url.pathname.match(/^\/csl\/([A-Za-z0-9_]{1,16})\.json$/);
  switch (`${request.method} ${url.pathname}`) {
    case 'POST /v1/accounts':
      return register(request, env);
    case 'GET /set':
      return page("Modlar to'plami", 'set', "launcherda Modlar, Do'stdan olish tugmasini bosing", '[A-Za-z0-9._%-]{1,60}\\/[a-z]{1,12}\\/[A-Za-z0-9.]+');
    case 'GET /room':
      return page('Xonaga taklif', 'room', 'launcherda Xonalar, Kod bilan tugmasini bosing', '[A-Z0-9]{8}');
    case 'GET /v1/me':
      return json(shown(await owner(request, env)));
    case 'DELETE /v1/me':
      return remove(await owner(request, env), env);
    case 'PUT /v1/skin':
      return wear(await owner(request, env), request, url, env);
    case 'POST /v1/minecraft':
      return challenge(await owner(request, env), env);
    case 'POST /v1/minecraft/confirm':
      return confirm(await owner(request, env), request, env);
    case 'GET /v1/worlds':
      return worlds(await owner(request, env), env);
    case 'GET /v1/worlds/host':
      return host(await owner(request, env), request, url, env);
    case 'POST /v1/rooms':
      return makeRoom(await owner(request, env), request, env);
    default:
      if (room) {
        return inRoom(await owner(request, env), room, request, url, env);
      }
      if (request.method === 'GET' && world) {
        return look(await owner(request, env), world[1], env);
      }
      if (request.method === 'GET' && join) {
        return visit(await owner(request, env), join[1], request, env);
      }
      if (request.method === 'GET' && texture) {
        return picture(texture[1], env);
      }
      if (request.method === 'GET' && player) {
        return profile(player[1], env);
      }
      throw new Refused(404, "Bunday manzil yo'q.");
  }
}

// --- pages that open the launcher ---

/**
 * Turns a link that every messenger shows into one that opens the launcher. What it is about stands after the #, which
 * a browser never sends, so the server does not learn who plays what with whom.
 */
function page(title, kind, hint, pattern) {
  return new Response(`<!DOCTYPE html>
<html lang="uz">
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="robots" content="noindex">
<title>Visudo Launcher: ${title}</title>
<style>
body { margin: 0; min-height: 100vh; display: grid; place-content: center; gap: 16px; padding: 24px; box-sizing: border-box;
  background: #0b0b0e; color: #f3efe6; font: 17px/1.5 system-ui, sans-serif; text-align: center; }
a { padding: 14px 28px; border-radius: 14px; background: #f0b429; color: #14110a; font-weight: 700; text-decoration: none; }
p { margin: 0; max-width: 30em; color: #b5b0a5; }
</style>
<h1>${title}</h1>
<a id="open" href="visudo://${kind}/">Visudo Launcher'da ochish</a>
<p>Kompyuterda: shu sahifa manzilini nusxalang va ${hint}.</p>
<script>
const what = location.hash.slice(1);
if (/^${pattern}$/.test(what)) {
  document.getElementById('open').href = 'visudo://${kind}/' + what;
}
</script>
</html>`, {
    headers: {
      'content-type': 'text/html; charset=utf-8',
      'cache-control': 'public, max-age=3600',
      'content-security-policy': "default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; base-uri 'none'; frame-ancestors 'none'",
      'referrer-policy': 'no-referrer',
      'x-content-type-options': 'nosniff',
    },
  });
}

// --- accounts ---

async function register(request, env) {
  const name = String((await body(request)).name ?? '');
  if (!NAME.test(name)) {
    throw new Refused(400, "Nom 3-16 belgidan iborat bo'lsin: lotin harflari, raqamlar va pastki chiziq.");
  }
  await limit(env, `new ${request.headers.get('cf-connecting-ip') ?? ''}`, 5, 24 * HOUR);
  const key = randomKey();
  const added = await env.DB.prepare('INSERT INTO accounts (key, name, created) VALUES (?, ?, ?) ON CONFLICT DO NOTHING')
    .bind(await sha256(key), name, now()).run();
  if (added.meta.changes !== 1) {
    throw new Refused(409, 'Bu nom band. Boshqasini tanlang.');
  }
  return json({ key, name }, 201);
}

async function owner(request, env) {
  const key = (request.headers.get('authorization') ?? '').replace(/^Bearer /, '');
  const account = key ? await env.DB.prepare('SELECT * FROM accounts WHERE key = ?').bind(await sha256(key)).first() : null;
  if (!account) {
    throw new Refused(401, "Visudo kaliti topilmadi. Uni to'liq kiritganingizni tekshiring.");
  }
  return account;
}

function shown(a) {
  return { name: a.name, skin: a.skin, model: a.model, minecraft: a.minecraft };
}

async function remove(account, env) {
  await env.DB.batch([
    env.DB.prepare('DELETE FROM worlds WHERE owner = ?').bind(account.key),
    env.DB.prepare('DELETE FROM accounts WHERE key = ?').bind(account.key),
    unused(env, account.skin),
  ]);
  return json({ deleted: true });
}

// --- skins ---

async function wear(account, request, url, env) {
  await limit(env, `skin ${account.key}`, 30, HOUR);
  const model = url.searchParams.get('model') === 'slim' ? 'slim' : 'default';
  const png = cleanSkin(await bytes(request));
  const hash = await sha256(png);
  await env.DB.batch([
    env.DB.prepare('INSERT INTO skins (hash, png) VALUES (?, ?) ON CONFLICT DO NOTHING').bind(hash, png),
    env.DB.prepare('UPDATE accounts SET skin = ?, model = ? WHERE key = ?').bind(hash, model, account.key),
    unused(env, account.skin),
  ]);
  return json({ ...shown(account), skin: hash, model });
}

/** Forgets a picture that nobody wears any more. */
function unused(env, hash) {
  return env.DB.prepare('DELETE FROM skins WHERE hash = ?1 AND NOT EXISTS (SELECT 1 FROM accounts WHERE skin = ?1)').bind(hash ?? '');
}

/** Checks the picture and keeps only the parts that draw it: no texts, places or files hidden in it get through. */
function cleanSkin(file) {
  const bad = () => new Refused(400, "Skin 64x64 yoki 64x32 o'lchamli PNG rasm bo'lishi kerak.");
  const signature = [0x89, 0x50, 0x4e, 0x47, 13, 10, 26, 10];
  if (file.length < 57 || signature.some((b, i) => file[i] !== b)) {
    throw bad();
  }
  const view = new DataView(file.buffer, file.byteOffset, file.byteLength);
  const kept = [file.subarray(0, 8)];
  const seen = new Set();
  let at = 8;
  while (!seen.has('IEND')) {
    if (at + 12 > file.length) {
      throw bad();
    }
    const length = view.getUint32(at);
    const type = String.fromCharCode(...file.subarray(at + 4, at + 8));
    const end = at + 12 + length;
    if (end > file.length || (seen.size === 0) !== (type === 'IHDR')) {
      throw bad();
    }
    if (type === 'IHDR') {
      const height = view.getUint32(at + 12);
      if (length !== 13 || view.getUint32(at + 8) !== 64 || (height !== 64 && height !== 32)) {
        throw bad();
      }
    }
    if (['IHDR', 'PLTE', 'tRNS', 'IDAT', 'IEND'].includes(type)) {
      kept.push(file.subarray(at, end));
    }
    seen.add(type);
    at = end;
  }
  if (!seen.has('IDAT')) {
    throw bad();
  }
  const out = new Uint8Array(kept.reduce((n, p) => n + p.length, 0));
  let to = 0;
  for (const part of kept) {
    out.set(part, to);
    to += part.length;
  }
  return out;
}

/** What the CustomSkinLoader mod asks for: https://mod-dev.skins.cat (CustomSkinAPI). */
async function profile(name, env) {
  const a = await env.DB.prepare('SELECT minecraft, skin, model FROM accounts WHERE minecraft = ? AND skin IS NOT NULL').bind(name).first();
  if (!a) {
    return json({ error: 'Topilmadi' }, 404, 60);
  }
  return json({ username: a.minecraft, skins: { [a.model]: a.skin } }, 200, 60);
}

async function picture(hash, env) {
  const row = await env.DB.prepare('SELECT png FROM skins WHERE hash = ?').bind(hash).first();
  if (!row) {
    throw new Refused(404, 'Skin topilmadi.');
  }
  return new Response(new Uint8Array(row.png), {
    headers: { 'content-type': 'image/png', 'cache-control': 'public, max-age=31536000, immutable', 'x-content-type-options': 'nosniff' },
  });
}

// --- whose Minecraft name it is ---

async function challenge(account, env) {
  const word = [...crypto.getRandomValues(new Uint8Array(20))].map((b) => b.toString(16).padStart(2, '0')).join('');
  await env.DB.prepare('UPDATE accounts SET word = ?, word_at = ? WHERE key = ?').bind(word, now(), account.key).run();
  return json({ serverId: word });
}

/** The same question every game server asks: did this player just "join" with our word? Only the real owner can. */
async function confirm(account, request, env) {
  const name = String((await body(request)).name ?? '');
  if (!NAME.test(name) || !account.word || now() - account.word_at > 120) {
    throw new Refused(400, "Minecraft nomini tasdiqlash vaqti tugadi. Qayta urinib ko'ring.");
  }
  await env.DB.prepare('UPDATE accounts SET word = NULL WHERE key = ?').bind(account.key).run();
  const root = env.SESSION_SERVER ?? 'https://sessionserver.mojang.com';
  const answer = await fetch(`${root}/session/minecraft/hasJoined?username=${name}&serverId=${account.word}`);
  if (answer.status === 204 || answer.status === 403) {
    throw new Refused(403, 'Mojang bu Minecraft nomini tasdiqlamadi.');
  }
  if (!answer.ok) {
    throw new Error(`hasJoined: HTTP ${answer.status}`);
  }
  const proven = String((await answer.json()).name ?? '');
  if (!NAME.test(proven)) {
    throw new Error('hasJoined: unexpected answer');
  }
  // The name may have belonged to another profile before: now it is proven to be here.
  await env.DB.batch([
    env.DB.prepare('UPDATE accounts SET minecraft = NULL WHERE minecraft = ? AND key <> ?').bind(proven, account.key),
    env.DB.prepare('UPDATE accounts SET minecraft = ? WHERE key = ?').bind(proven, account.key),
  ]);
  return json({ ...shown(account), minecraft: proven });
}

// --- worlds of friends ---

/** Worlds that are open right now to everybody who has a Visudo profile. */
async function worlds(account, env) {
  const rows = await env.DB.prepare('SELECT id, player, name, version, players FROM worlds WHERE open = 1 AND seen > ? AND owner <> ? ORDER BY seen DESC LIMIT 50')
    .bind(now() - SILENCE, account.key).all();
  return json({ worlds: rows.results });
}

/** One world by its code, listed or not. */
async function look(account, id, env) {
  await limit(env, `look ${account.key}`, 120, HOUR);
  const row = await env.DB.prepare('SELECT id, player, name, version, players FROM worlds WHERE id = ? AND seen > ?').bind(id, now() - SILENCE).first();
  if (!row) {
    throw new Refused(404, "Bunday kodli ochiq olam yo'q.");
  }
  return json(row);
}

/** The player's launcher calls from next to the world and stays on the line. */
async function host(account, request, url, env) {
  socketOnly(request, env);
  await limit(env, `host ${account.key}`, 60, HOUR);
  const name = plain(url.searchParams.get('name'), 40) || 'Olam';
  const version = plain(url.searchParams.get('version'), 24);
  const id = code();
  const room = url.searchParams.get('room');
  if (room !== null) {
    // The world of a room is found through the room, never in the open list.
    await ask(env, room, { op: 'open', lease: url.searchParams.get('lease'), world: id });
  }
  await env.DB.batch([
    env.DB.prepare('DELETE FROM worlds WHERE seen < ? OR owner = ?').bind(now() - SILENCE, account.key),
    env.DB.prepare('INSERT INTO worlds (id, owner, player, name, version, open, players, seen) VALUES (?, ?, ?, ?, ?, ?, 0, ?)')
      .bind(id, account.key, account.name, name, version, room === null && url.searchParams.get('open') === '1' ? 1 : 0, now()),
  ]);
  return line(env, account.key, request, { role: 'host', id, room });
}

async function visit(account, id, request, env) {
  socketOnly(request, env);
  await limit(env, `join ${account.key}`, 200, HOUR);
  const world = await env.DB.prepare('SELECT owner FROM worlds WHERE id = ? AND seen > ?').bind(id, now() - SILENCE).first();
  if (!world) {
    throw new Refused(404, 'Bu olam yopilgan.');
  }
  return line(env, world.owner, request, { role: 'guest', id, name: account.name });
}

function socketOnly(request, env) {
  if (!env.WORLDS) {
    throw new Refused(501, "Bu serverda uzoqdan o'ynash yoqilmagan.");
  }
  if ((request.headers.get('upgrade') ?? '').toLowerCase() !== 'websocket') {
    throw new Refused(426, 'WebSocket kerak.');
  }
}

/** Hands the connection to the object that belongs to this host. The secret key stays here. */
function line(env, owner, request, what) {
  const headers = new Headers({ upgrade: 'websocket', 'x-visudo': JSON.stringify(what) });
  return env.WORLDS.get(env.WORLDS.idFromName(owner)).fetch(new Request('https://world/', { headers }));
}

/** Letters, digits and signs on one line; whatever could draw outside of its line is left out. */
function plain(text, most) {
  return [...String(text ?? '').replace(/[\p{C}\p{Zl}\p{Zp}§]/gu, '')].slice(0, most).join('').trim();
}

/**
 * One open world: the host's line and those of the guests. Messages to and from the host start with two bytes, the
 * guest's number. The object sleeps while nobody says anything, so everything it must know hangs on the connections.
 */
export class World {
  constructor(ctx, env) {
    this.ctx = ctx;
    this.env = env;
  }

  async fetch(request) {
    const what = JSON.parse(request.headers.get('x-visudo'));
    const [client, server] = Object.values(new WebSocketPair());
    const host = this.host();
    if (what.role === 'host') {
      for (const old of this.ctx.getWebSockets()) {
        close(old, 'yangi ulanish');
      }
      this.ctx.acceptWebSocket(server, ['host', what.id]);
      server.serializeAttachment({ role: 'host', id: what.id, room: what.room, next: 1 });
      server.send(JSON.stringify({ code: what.id }));
      return new Response(null, { status: 101, webSocket: client });
    }
    const at = host?.deserializeAttachment();
    if (!host || at.id !== what.id) {
      return json({ error: 'Bu olam yopilgan.' }, 404);
    }
    if (this.ctx.getWebSockets('guest').length >= MOST_GUESTS) {
      return json({ error: "Olamda joy qolmadi." }, 429);
    }
    const number = at.next;
    host.serializeAttachment({ ...at, next: number % 65535 + 1 });
    this.ctx.acceptWebSocket(server, ['guest', `guest ${number}`]);
    server.serializeAttachment({ role: 'guest', number });
    host.send(JSON.stringify({ in: number, name: what.name }));
    return new Response(null, { status: 101, webSocket: client });
  }

  /** The newest one: an old line can hang on for a moment after a new one was made. */
  host() {
    return this.ctx.getWebSockets('host').filter((s) => s.readyState === 1).at(-1);
  }

  async webSocketMessage(socket, message) {
    const at = socket.deserializeAttachment();
    if (typeof message !== 'string') {
      if (message.byteLength > MOST_MESSAGE) {
        close(socket, 'juda katta');
        return;
      }
      this.pass(at, new Uint8Array(message));
      return;
    }
    if (at.role !== 'host' || message.length > 200) {
      return;
    }
    let o;
    try {
      o = JSON.parse(message);
    } catch {
      return;
    }
    if (Number.isInteger(o?.out)) {
      this.ctx.getWebSockets(`guest ${o.out}`).forEach((s) => close(s, 'olam yopdi'));
    } else if (Number.isInteger(o?.here)) {
      await this.env.DB.prepare('UPDATE worlds SET seen = ?, players = ? WHERE id = ?')
        .bind(now(), Math.max(0, Math.min(MOST_GUESTS, o.here)), at.id).run();
      await this.tell(at, { op: 'beat', players: o.here });
      // The host hangs up when it hears nothing for long.
      socket.send('{}');
    }
  }

  /** Lets the room know how its world is doing. */
  async tell(at, what) {
    if (at.room) {
      try {
        await ask(this.env, at.room, { ...what, world: at.id });
      } catch (e) {
        // The room may be gone; the world goes on without it.
        console.error(String(e));
      }
    }
  }

  pass(at, data) {
    if (at.role === 'guest') {
      const both = new Uint8Array(data.length + 2);
      both[0] = at.number >> 8;
      both[1] = at.number & 255;
      both.set(data, 2);
      this.host()?.send(both);
    } else if (data.length > 2) {
      this.ctx.getWebSockets(`guest ${data[0] << 8 | data[1]}`).forEach((s) => s.readyState === 1 && s.send(data.subarray(2)));
    }
  }

  async webSocketClose(socket) {
    await this.gone(socket);
  }

  async webSocketError(socket) {
    await this.gone(socket);
  }

  async gone(socket) {
    const at = socket.deserializeAttachment();
    close(socket, '');
    if (at.role === 'guest') {
      this.host()?.send(JSON.stringify({ out: at.number }));
      return;
    }
    await this.env.DB.prepare('DELETE FROM worlds WHERE id = ?').bind(at.id).run();
    await this.tell(at, { op: 'closed' });
    if (!this.host()) {
      this.ctx.getWebSockets('guest').forEach((s) => close(s, 'olam yopildi'));
    }
  }
}

// --- rooms ---

async function makeRoom(account, request, env) {
  const wish = await body(request);
  const name = plain(wish.name, 40);
  const version = plain(wish.version, 24);
  if (!name || !/^[A-Za-z0-9][A-Za-z0-9._ -]*$/.test(version)) {
    throw new Refused(400, 'Xona nomi yoki versiyasi yozilmagan.');
  }
  await limit(env, `room ${account.key}`, 10, 24 * HOUR);
  const id = code();
  await ask(env, id, { op: 'make', who: account.key, info: { name, version, by: account.name, owner: account.key } });
  return json({ code: id, name, version }, 201);
}

/** Everybody who has a profile and knows the code may come in; it is as good as a key, so it is long. */
async function inRoom(account, [, id, verb, piece], request, url, env) {
  const who = { who: account.key, name: account.name };
  const lease = url.searchParams.get('lease');
  switch (`${request.method} ${piece ? 'piece' : verb ?? ''}`) {
    case 'GET ':
      await limit(env, `look ${account.key}`, 1500, HOUR);
      return ask(env, id, { op: 'look', ...who });
    case 'DELETE ':
      return ask(env, id, { op: 'remove', ...who });
    case 'POST enter':
      await limit(env, `look ${account.key}`, 1500, HOUR);
      return ask(env, id, { op: 'enter', ...who });
    case 'POST leave':
      return ask(env, id, { op: 'leave', lease });
    case 'POST have':
      return ask(env, id, { op: 'have', lease }, await bytes(request, MOST_LIST));
    case 'POST save':
      return ask(env, id, { op: 'save', lease }, await bytes(request, MOST_LIST));
    case 'PUT piece':
      return ask(env, id, { op: 'put', lease, piece }, await bytes(request, MOST_PIECE));
    case 'GET piece':
      return ask(env, id, { op: 'get', piece });
    default:
      throw new Refused(404, "Bunday manzil yo'q.");
  }
}

/** Asks the object that keeps this room. What it refuses is refused here as well. */
async function ask(env, id, what, data) {
  if (!env.ROOMS) {
    throw new Refused(501, 'Bu serverda xonalar yoqilmagan.');
  }
  if (!/^[A-Z0-9]{8}$/.test(id)) {
    throw new Refused(404, "Bunday kodli xona yo'q.");
  }
  const answer = await env.ROOMS.get(env.ROOMS.idFromName(id)).fetch(new Request('https://room/', {
    method: 'POST', headers: { 'x-visudo': encodeURIComponent(JSON.stringify(what)) }, body: data,
  }));
  if (answer.status >= 400) {
    throw new Refused(answer.status, (await answer.json()).error ?? '');
  }
  return answer;
}

/**
 * One room: the files of its world, and who has them now. Only the player with the lease can send files, and nobody
 * else gets one while the world is open or on its way back.
 */
export class Room {
  constructor(ctx, env) {
    this.ctx = ctx;
    this.env = env;
    this.sql = ctx.storage.sql;
    this.sql.exec('CREATE TABLE IF NOT EXISTS notes (id TEXT PRIMARY KEY, text TEXT NOT NULL)');
    this.sql.exec('CREATE TABLE IF NOT EXISTS pieces (hash TEXT PRIMARY KEY, data BLOB NOT NULL)');
  }

  note(id) {
    const row = this.sql.exec('SELECT text FROM notes WHERE id = ?', id).toArray()[0];
    return row ? JSON.parse(row.text) : null;
  }

  keep(id, value) {
    this.sql.exec('INSERT INTO notes (id, text) VALUES (?, ?) ON CONFLICT (id) DO UPDATE SET text = excluded.text', id, JSON.stringify(value));
  }

  async fetch(request) {
    const what = JSON.parse(decodeURIComponent(request.headers.get('x-visudo')));
    try {
      const data = new Uint8Array(await request.arrayBuffer());
      return this[`${what.op}Room`](what, data);
    } catch (e) {
      if (e instanceof Refused) {
        return json({ error: e.message }, e.status);
      }
      throw e;
    }
  }

  info() {
    const info = this.note('info');
    if (!info) {
      throw new Refused(404, "Bunday kodli xona yo'q.");
    }
    return info;
  }

  /** The lease, whether or not it has run out. */
  held(token) {
    this.info();
    const lease = this.note('lease');
    if (!token || lease?.token !== token) {
      throw new Refused(409, "Xonani boshqa o'yinchi davom ettirgan.");
    }
    return lease;
  }

  /** The lease while it means something. */
  lease() {
    const lease = this.note('lease');
    return lease && now() < lease.until ? lease : null;
  }

  makeRoom({ info }) {
    this.keep('info', { ...info, made: now() });
    this.keep('files', { epoch: 0, files: [] });
    return json({});
  }

  lookRoom({ who }) {
    const info = this.info();
    const lease = this.lease();
    return json({ name: info.name, version: info.version, by: info.by, mine: info.owner === who, state: lease?.state ?? 'empty',
      host: lease?.name ?? '', world: lease?.state === 'open' ? lease.world : '', players: lease?.state === 'open' ? lease.players + 1 : 0 });
  }

  enterRoom({ who, name }) {
    const info = this.info();
    const lease = this.lease();
    if (lease?.state === 'open') {
      return json({ role: 'guest', world: lease.world, host: lease.name, name: info.name, version: info.version });
    }
    // Whoever comes back after a crash while opening or saving does not have to wait for themselves.
    if (lease && lease.who !== who) {
      return json({ role: 'wait', state: lease.state, host: lease.name, name: info.name, version: info.version });
    }
    const token = randomKey();
    this.keep('lease', { token, who, name, state: 'opening', world: '', players: 0, until: now() + OPENING });
    return json({ role: 'host', lease: token, name: info.name, version: info.version, ...this.note('files') });
  }

  leaveRoom({ lease }) {
    this.held(lease);
    this.sql.exec("DELETE FROM notes WHERE id = 'lease'");
    return json({});
  }

  openRoom({ lease, world }) {
    this.keep('lease', { ...this.held(lease), state: 'open', world, players: 0, until: now() + SILENCE });
    return json({});
  }

  beatRoom({ world, players }) {
    const lease = this.note('lease');
    if (lease?.world === world) {
      this.keep('lease', { ...lease, players: Math.max(0, Math.min(MOST_GUESTS, players)), until: now() + SILENCE });
    }
    return json({});
  }

  /** The line to the player with the world is gone: now the files should come back. */
  closedRoom({ world }) {
    const lease = this.note('lease');
    if (lease?.world === world && lease.state === 'open') {
      this.keep('lease', { ...lease, state: 'saving', until: now() + SAVING });
    }
    return json({});
  }

  /** Tells which pieces of a list are not here yet. Whoever is still sending keeps the lease. */
  haveRoom({ lease }, data) {
    this.keep('lease', { ...this.held(lease), state: 'saving', until: now() + SAVING });
    const wanted = pieces(parse(data).pieces);
    return json({ missing: wanted.filter((h) => !this.sql.exec('SELECT 1 FROM pieces WHERE hash = ?', h).toArray().length) });
  }

  putRoom({ lease, piece }, data) {
    const held = this.held(lease);
    if (this.sql.exec('SELECT count(*) AS n FROM pieces').one().n >= MOST_PIECES * 2) {
      throw new Refused(413, 'Xona juda katta bo\'lib ketdi.');
    }
    this.sql.exec('INSERT INTO pieces (hash, data) VALUES (?, ?) ON CONFLICT DO NOTHING', piece, data);
    this.keep('lease', { ...held, state: 'saving', until: now() + SAVING });
    return json({});
  }

  getRoom({ piece }) {
    this.info();
    const row = this.sql.exec('SELECT data FROM pieces WHERE hash = ?', piece).toArray()[0];
    if (!row) {
      throw new Refused(404, 'Fayl topilmadi.');
    }
    return new Response(row.data, { headers: { 'content-type': 'application/octet-stream', 'cache-control': 'no-store' } });
  }

  /** Everything or nothing: the old world stays until every piece of the new one is here. */
  saveRoom({ lease }, data) {
    this.held(lease);
    const files = parse(data).files;
    if (!Array.isArray(files) || !files.length || files.length > MOST_FILES
        || !files.every((f) => typeof f?.path === 'string' && FILE.test(f.path) && Number.isSafeInteger(f.size) && f.size >= 0)) {
      throw new Refused(400, "Olam fayllari ro'yxati noto'g'ri.");
    }
    const used = new Set(files.flatMap((f) => pieces(f.pieces)));
    if (used.size > MOST_PIECES) {
      throw new Refused(413, "Xona juda katta bo'lib ketdi.");
    }
    const here = new Set(this.sql.exec('SELECT hash FROM pieces').toArray().map((r) => r.hash));
    if ([...used].some((h) => !here.has(h))) {
      throw new Refused(422, "Olamning bir qismi yetib kelmadi. Qayta urinib ko'ring.");
    }
    const epoch = this.note('files').epoch + 1;
    this.ctx.storage.transactionSync(() => {
      this.keep('files', { epoch, files: files.map((f) => ({ path: f.path, size: f.size, pieces: f.pieces })) });
      [...here].filter((h) => !used.has(h)).forEach((h) => this.sql.exec('DELETE FROM pieces WHERE hash = ?', h));
      this.sql.exec("DELETE FROM notes WHERE id = 'lease'");
    });
    return json({ epoch });
  }

  removeRoom({ who }) {
    if (this.info().owner !== who) {
      throw new Refused(403, "Xonani faqat uni ochgan o'yinchi o'chira oladi.");
    }
    this.sql.exec('DELETE FROM notes');
    this.sql.exec('DELETE FROM pieces');
    return json({ deleted: true });
  }
}

function parse(data) {
  try {
    return JSON.parse(new TextDecoder().decode(data)) ?? {};
  } catch {
    throw new Refused(400, "So'rov noto'g'ri.");
  }
}

function pieces(list) {
  if (!Array.isArray(list) || list.length > MOST_PIECES || !list.every((h) => typeof h === 'string' && /^[0-9a-f]{64}$/.test(h))) {
    throw new Refused(list?.length > MOST_PIECES ? 413 : 400, "Xona juda katta yoki ro'yxat noto'g'ri.");
  }
  return list;
}

function close(socket, why) {
  try {
    socket.close(1000, why);
  } catch {
    // Closed already.
  }
}

// --- small helpers ---

async function body(request) {
  try {
    const o = JSON.parse(new TextDecoder().decode(await bytes(request)));
    return o && typeof o === 'object' ? o : {};
  } catch (e) {
    if (e instanceof Refused) {
      throw e;
    }
    throw new Refused(400, "So'rov noto'g'ri.");
  }
}

async function bytes(request, most = MAX_SKIN) {
  if (Number(request.headers.get('content-length') ?? 0) > most) {
    throw new Refused(413, 'Fayl juda katta.');
  }
  const data = new Uint8Array(await request.arrayBuffer());
  if (data.length > most) {
    throw new Refused(413, 'Fayl juda katta.');
  }
  return data;
}

/** Allows a number of uses in a stretch of time. Addresses are kept only as hashes, and only until then. */
async function limit(env, what, most, seconds) {
  const id = await sha256(what);
  const row = (await env.DB.batch([
    env.DB.prepare('DELETE FROM limits WHERE until < ?').bind(now()),
    env.DB.prepare('INSERT INTO limits (id, used, until) VALUES (?, 1, ?) ON CONFLICT (id) DO UPDATE SET used = used + 1 RETURNING used')
      .bind(id, now() + seconds),
  ]))[1].results[0];
  if (row.used > most) {
    throw new Refused(429, "Juda ko'p urinish. Keyinroq qayta urinib ko'ring.");
  }
}

function code() {
  return [...crypto.getRandomValues(new Uint8Array(8))].map((b) => LETTERS[b % 32]).join('');
}

function randomKey() {
  const letters = [...crypto.getRandomValues(new Uint8Array(20))].map((b) => LETTERS[b % 32]);
  return [0, 5, 10, 15].map((i) => letters.slice(i, i + 5).join('')).join('-');
}

async function sha256(data) {
  const hash = await crypto.subtle.digest('SHA-256', typeof data === 'string' ? new TextEncoder().encode(data) : data);
  return [...new Uint8Array(hash)].map((b) => b.toString(16).padStart(2, '0')).join('');
}

function now() {
  return Math.floor(Date.now() / 1000);
}

function json(value, status = 200, seconds = 0) {
  return new Response(JSON.stringify(value), {
    status,
    headers: { 'content-type': 'application/json; charset=utf-8', 'cache-control': seconds ? `public, max-age=${seconds}` : 'no-store' },
  });
}
