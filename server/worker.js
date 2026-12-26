// Visudo server: a Cloudflare Worker with one D1 database bound as DB and a Durable Object class bound as WORLDS.
// How to set it up: docs/VISUDO-SERVER.md
//
// It keeps a name, a skin and a Minecraft name. No e-mail, password or Microsoft token ever comes here. An account is
// opened with a random key, and only the key's hash is stored. A skin is shown to others only for a Minecraft name that
// Mojang has confirmed, so nobody can dress somebody else.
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
  const player = url.pathname.match(/^\/csl\/([A-Za-z0-9_]{1,16})\.json$/);
  switch (`${request.method} ${url.pathname}`) {
    case 'POST /v1/accounts':
      return register(request, env);
    case 'GET /set':
      return page();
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
    default:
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

// --- sets of mods ---

/**
 * Turns a link that every messenger shows into one that opens the launcher. The set stands after the #, which a browser
 * never sends, so the server does not learn what anybody plays with.
 */
const PAGE = `<!DOCTYPE html>
<html lang="uz">
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="robots" content="noindex">
<title>Visudo Launcher: modlar to'plami</title>
<style>
body { margin: 0; min-height: 100vh; display: grid; place-content: center; gap: 16px; padding: 24px; box-sizing: border-box;
  background: #0b0b0e; color: #f3efe6; font: 17px/1.5 system-ui, sans-serif; text-align: center; }
a { padding: 14px 28px; border-radius: 14px; background: #f0b429; color: #14110a; font-weight: 700; text-decoration: none; }
p { margin: 0; max-width: 30em; color: #b5b0a5; }
</style>
<h1>Modlar to'plami</h1>
<a id="open" href="visudo://set/">Visudo Launcher'da ochish</a>
<p>Kompyuterda: shu sahifa manzilini nusxalang va launcherda Modlar, Do'stdan olish tugmasini bosing.</p>
<script>
const set = location.hash.slice(1);
if (/^[A-Za-z0-9._%-]{1,60}\\/[a-z]{1,12}\\/[A-Za-z0-9.]+$/.test(set)) {
  document.getElementById('open').href = 'visudo://set/' + set;
}
</script>
</html>`;

async function page() {
  return new Response(PAGE, {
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
  const id = [...crypto.getRandomValues(new Uint8Array(8))].map((b) => LETTERS[b % 32]).join('');
  await env.DB.batch([
    env.DB.prepare('DELETE FROM worlds WHERE seen < ? OR owner = ?').bind(now() - SILENCE, account.key),
    env.DB.prepare('INSERT INTO worlds (id, owner, player, name, version, open, players, seen) VALUES (?, ?, ?, ?, ?, ?, 0, ?)')
      .bind(id, account.key, account.name, name, version, url.searchParams.get('open') === '1' ? 1 : 0, now()),
  ]);
  return line(env, account.key, request, { role: 'host', id });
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
      server.serializeAttachment({ role: 'host', id: what.id, next: 1 });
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
      // The host hangs up when it hears nothing for long.
      socket.send('{}');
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
    if (!this.host()) {
      this.ctx.getWebSockets('guest').forEach((s) => close(s, 'olam yopildi'));
    }
  }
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

async function bytes(request) {
  if (Number(request.headers.get('content-length') ?? 0) > MAX_SKIN) {
    throw new Refused(413, 'Fayl juda katta.');
  }
  const data = new Uint8Array(await request.arrayBuffer());
  if (data.length > MAX_SKIN) {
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
