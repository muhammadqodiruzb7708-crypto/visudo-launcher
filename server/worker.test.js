import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { createServer } from 'node:http';
import { after, before, test } from 'node:test';
import { DatabaseSync } from 'node:sqlite';
import { deflateSync } from 'node:zlib';
import { database, serve } from './local.mjs';
// A copy of its own: the first one has already made its tables in another database.
import worker, { World } from './worker.js?worlds';
import roomWorker, { Room } from './worker.js?rooms';

let site;
let mojang;
let root;
/** Name of the player that "Mojang" saw joining, by the word he joined with. */
const joined = new Map();
let first;

before(async () => {
  mojang = createServer((req, res) => {
    const q = new URL(req.url, 'http://x').searchParams;
    const name = joined.get(q.get('serverId'));
    const ok = name && name.toLowerCase() === q.get('username').toLowerCase();
    res.writeHead(ok ? 200 : 204, { 'content-type': 'application/json' });
    res.end(ok ? JSON.stringify({ id: '0', name }) : undefined);
  });
  await new Promise((done) => mojang.listen(0, '127.0.0.1', done));
  site = await serve(0, { DB: database(), SESSION_SERVER: `http://127.0.0.1:${mojang.address().port}` });
  root = `http://127.0.0.1:${site.address().port}`;
});
after(() => {
  site.close();
  mojang.close();
});

async function call(method, path, key, body) {
  const r = await fetch(root + path, {
    method,
    headers: key ? { authorization: `Bearer ${key}` } : {},
    body: body === undefined || body instanceof Uint8Array ? body : JSON.stringify(body),
  });
  return { status: r.status, body: await r.json() };
}

function chunk(type, data) {
  const head = Buffer.alloc(8);
  head.writeUInt32BE(data.length);
  head.write(type, 4, 'latin1');
  return Buffer.concat([head, data, Buffer.alloc(4)]);
}

function png(width, height, shade, ...extra) {
  const size = Buffer.from([0, 0, 0, width, 0, 0, 0, height, 8, 6, 0, 0, 0]);
  return Buffer.concat([Buffer.from([0x89, 0x50, 0x4e, 0x47, 13, 10, 26, 10]), chunk('IHDR', size), ...extra,
    chunk('IDAT', deflateSync(Buffer.alloc((width * 4 + 1) * height, shade))), chunk('IEND', Buffer.alloc(0))]);
}

async function prove(key, name) {
  const { body } = await call('POST', '/v1/minecraft', key, {});
  joined.set(body.serverId, name);
  return call('POST', '/v1/minecraft/confirm', key, { name });
}

test('others see a skin only on a Minecraft name that was proven', async () => {
  const ali = (await call('POST', '/v1/accounts', null, { name: 'Ali_uz' })).body;
  assert.match(ali.key, /^([A-Z2-9]{5}-){3}[A-Z2-9]{5}$/);
  assert.equal((await call('POST', '/v1/accounts', null, { name: 'ali_UZ' })).status, 409);

  const secret = chunk('tEXt', Buffer.from('Comment\0hidden words'));
  const put = await call('PUT', '/v1/skin?model=slim', ali.key, png(64, 64, 9, secret));
  assert.equal(put.status, 200);
  const file = await fetch(`${root}/csl/textures/${put.body.skin}`);
  const bytes = Buffer.from(await file.arrayBuffer());
  assert.deepEqual(bytes, png(64, 64, 9), 'texts inside the picture are dropped');
  assert.equal(createHash('sha256').update(bytes).digest('hex'), put.body.skin);

  assert.equal((await call('GET', '/csl/Ali_uz.json')).status, 404);
  const { body } = await call('POST', '/v1/minecraft', ali.key, {});
  assert.equal(body.serverId.length, 40);
  assert.equal((await call('POST', '/v1/minecraft/confirm', ali.key, { name: 'Notch' })).status, 403);
  assert.equal((await call('POST', '/v1/minecraft/confirm', ali.key, { name: 'Notch' })).status, 400, 'a word works once');
  assert.equal((await prove(ali.key, 'AliMC')).body.minecraft, 'AliMC');
  assert.deepEqual((await call('GET', '/csl/alimc.json')).body, { username: 'AliMC', skins: { slim: put.body.skin } });

  // The game account is sold or shared: the newest proof counts.
  const vali = (await call('POST', '/v1/accounts', null, { name: 'Vali' })).body;
  await prove(vali.key, 'AliMC');
  assert.equal((await call('GET', '/v1/me', ali.key)).body.minecraft, null);
});

test('a picture disappears with its last wearer', async () => {
  const a = (await call('POST', '/v1/accounts', null, { name: 'First' })).body;
  const b = (await call('POST', '/v1/accounts', null, { name: 'Second' })).body;
  first = a.key;
  const { skin } = (await call('PUT', '/v1/skin', a.key, png(64, 32, 1))).body;
  await call('PUT', '/v1/skin', b.key, png(64, 32, 1));
  await call('PUT', '/v1/skin', a.key, png(64, 64, 2));
  assert.equal((await fetch(`${root}/csl/textures/${skin}`)).status, 200);
  assert.equal((await call('DELETE', '/v1/me', b.key)).status, 200);
  assert.equal((await fetch(`${root}/csl/textures/${skin}`)).status, 404);
  assert.equal((await call('GET', '/v1/me', b.key)).status, 401);
});

test('nonsense is refused', async () => {
  const key = first;
  assert.equal((await call('POST', '/v1/accounts', null, { name: 'x' })).status, 400);
  assert.equal((await call('POST', '/v1/accounts', null, { name: 'Sixth' })).status, 429, 'five a day from one address');
  assert.equal((await call('GET', '/v1/me', 'AAAAA-AAAAA-AAAAA-AAAAA')).status, 401);
  assert.equal((await call('PUT', '/v1/skin', key, png(65, 64, 1))).status, 400);
  assert.equal((await call('PUT', '/v1/skin', key, Buffer.from('<html>'.repeat(20)))).status, 400);
  assert.equal((await call('PUT', '/v1/skin', key, png(64, 64, 1).subarray(0, 60))).status, 400);
  assert.equal((await call('PUT', '/v1/skin', key, Buffer.alloc(70000))).status, 413);
  assert.equal((await call('GET', '/csl/%27OR1.json')).status, 404);
});

/** Connections and an object that behave like Cloudflare's, without the network. */
function room() {
  const env = { DB: database(), objects: new Map() };
  env.WORLDS = {
    idFromName: (name) => name,
    get(name) {
      if (!env.objects.has(name)) {
        const lines = [];
        const ctx = {
          acceptWebSocket: (s, tags) => lines.push(Object.assign(s, { tags })),
          getWebSockets: (tag) => lines.filter((s) => s.readyState === 1 && (!tag || s.tags.includes(tag))),
        };
        env.objects.set(name, new World(ctx, env));
      }
      return env.objects.get(name);
    },
  };
  return env;
}

class Line {
  readyState = 1;
  got = [];
  send(m) {
    this.got.push(typeof m === 'string' ? JSON.parse(m) : [...m]);
  }
  close() {
    this.readyState = 3;
  }
  serializeAttachment(a) {
    this.kept = structuredClone(a);
  }
  deserializeAttachment() {
    return structuredClone(this.kept);
  }
}

test('worlds of friends: listed, joined, passed on and closed', async () => {
  const env = room();
  const lines = [];
  const RealResponse = globalThis.Response;
  globalThis.WebSocketPair = class {
    constructor() {
      this[0] = new Line();
      this[1] = new Line();
      lines.push(this[1]);
    }
  };
  // Node's own Response knows no answer 101.
  globalThis.Response = class extends RealResponse {
    constructor(body, init) {
      super(body, init?.status === 101 ? { status: 200 } : init);
    }
  };
  try {
    const ask = async (path, key, socket = false) => {
      const r = await worker.fetch(new Request(`https://v${path}`, {
        headers: { ...(key && { authorization: `Bearer ${key}` }), ...(socket && { upgrade: 'websocket' }) },
      }), env);
      return { status: r.status, body: socket && r.ok ? null : await r.json() };
    };
    const open = async (name) => (await (await worker.fetch(new Request('https://v/v1/accounts', { method: 'POST', body: JSON.stringify({ name }) }), env)).json()).key;
    const ali = await open('Ali_uz');
    const vali = await open('Vali_uz');

    assert.equal((await ask('/v1/worlds')).status, 401);
    assert.equal((await ask('/v1/worlds/host?name=x&version=1.21.1', ali)).status, 426);
    assert.equal((await ask(`/v1/worlds/host?name=${encodeURIComponent('Qal\u202E\n§aa')}&version=1.21.1&open=1`, ali, true)).status, 200);
    const host = lines[0];
    const { code } = host.got[0];
    assert.match(code, /^[A-Z0-9]{8}$/);
    const world = { id: code, player: 'Ali_uz', name: 'Qalaa', version: '1.21.1', players: 0 };
    assert.deepEqual((await ask('/v1/worlds', vali)).body.worlds.map((w) => ({ ...w })), [world]);
    assert.deepEqual((await ask('/v1/worlds', ali)).body.worlds, [], 'not their own');
    assert.equal((await ask(`/v1/worlds/${code}`, vali)).body.player, 'Ali_uz');
    assert.equal((await ask('/v1/worlds/AAAAAAAA/join', vali, true)).status, 404);

    const object = [...env.objects.values()][0];
    assert.equal((await ask(`/v1/worlds/${code}/join`, vali, true)).status, 200);
    assert.equal((await ask(`/v1/worlds/${code}/join`, vali, true)).status, 200);
    assert.deepEqual(host.got.slice(1), [{ in: 1, name: 'Vali_uz' }, { in: 2, name: 'Vali_uz' }]);
    const [, first, second] = lines;
    await object.webSocketMessage(first, new Uint8Array([7, 8]).buffer);
    assert.deepEqual(host.got.at(-1), [0, 1, 7, 8]);
    await object.webSocketMessage(host, new Uint8Array([0, 2, 9]).buffer);
    assert.deepEqual([first.got, second.got], [[], [[9]]], 'only the one it is for');
    await object.webSocketMessage(first, '{"out":2}');
    assert.equal(second.readyState, 1, 'a guest cannot send others away');
    await object.webSocketMessage(host, '{"here":2}');
    assert.equal((await ask('/v1/worlds', vali)).body.worlds[0].players, 2);
    await object.webSocketMessage(host, '{"out":2}');
    assert.equal(second.readyState, 3);
    first.readyState = 3;
    await object.webSocketClose(first);
    assert.deepEqual(host.got.at(-1), { out: 1 });

    // A second line of the same host takes the place of the first one.
    await ask('/v1/worlds/host?name=B&version=1.21.1&open=0', ali, true);
    assert.equal(host.readyState, 3);
    await object.webSocketClose(host);
    assert.deepEqual((await ask('/v1/worlds', vali)).body.worlds, [], 'for friends with the code only');
    const again = lines.at(-1).got[0].code;
    assert.equal((await ask(`/v1/worlds/${again}`, vali)).status, 200);
    lines.at(-1).readyState = 3;
    await object.webSocketClose(lines.at(-1));
    assert.equal((await ask(`/v1/worlds/${again}`, vali)).status, 404);
  } finally {
    globalThis.Response = RealResponse;
  }
});

test('the pages open the launcher and nothing else', async () => {
  const invitation = await (await fetch(`${root}/room`)).text();
  assert.match(invitation, /visudo:\/\/room\//);
  const r = await fetch(`${root}/set`);
  assert.equal(r.status, 200);
  assert.match(r.headers.get('content-type'), /^text\/html/);
  assert.match(r.headers.get('content-security-policy'), /default-src 'none'/);
  const script = (await r.text()).match(/<script>([^]*)<\/script>/)[1];
  const open = (hash) => {
    const link = { href: 'visudo://set/' };
    new Function('location', 'document', script)({ hash }, { getElementById: () => link });
    return link.href;
  };
  assert.equal(open('#1.21.1/fabric/AANobbMI.gvQqBUqZ'), 'visudo://set/1.21.1/fabric/AANobbMI.gvQqBUqZ');
  for (const bad of ['', '#javascript:alert(1)', '#1.21.1/fabric/<b>', '#//evil.example/x']) {
    assert.equal(open(bad), 'visudo://set/');
  }
});

/** Cloudflare's storage inside an object, as far as rooms need it. */
function storage() {
  const db = new DatabaseSync(':memory:');
  return {
    sql: {
      exec(text, ...values) {
        const q = db.prepare(text);
        const rows = q.columns().length ? q.all(...values) : (q.run(...values), []);
        return { toArray: () => rows, one: () => rows[0] };
      },
    },
    transactionSync: (work) => work(),
  };
}

test('a room: one opens it, others come in, and its world goes on to the next player', async () => {
  const rooms = new Map();
  const env = {
    DB: database(),
    ROOMS: {
      idFromName: (name) => name,
      get(id) {
        if (!rooms.has(id)) {
          rooms.set(id, new Room({ storage: storage() }, env));
        }
        return rooms.get(id);
      },
    },
  };
  const ask = async (method, path, key, body) => {
    const r = await roomWorker.fetch(new Request(`https://v${path}`, {
      method, headers: { authorization: `Bearer ${key}` }, body: body === undefined || body instanceof Uint8Array ? body : JSON.stringify(body),
    }), env);
    return { status: r.status, body: r.headers.get('content-type').startsWith('application/json') ? await r.json() : new Uint8Array(await r.arrayBuffer()) };
  };
  const key = async (name) => (await ask('POST', '/v1/accounts', '', { name })).body.key;
  const ali = await key('Ali_uz');
  const vali = await key('Vali_uz');
  const { code } = (await ask('POST', '/v1/rooms', ali, { name: 'Bizning\u202E xona', version: '1.21.1' })).body;
  const at = `/v1/rooms/${code}`;
  assert.equal((await ask('GET', '/v1/rooms/AAAAAAAA', ali)).status, 404);
  assert.equal((await ask('POST', '/v1/rooms', ali, { name: 'x', version: '../..' })).status, 400);
  assert.equal((await ask('GET', at, 'nobody')).status, 401);

  const first = (await ask('POST', `${at}/enter`, ali)).body;
  assert.deepEqual([first.role, first.name, first.epoch, first.files], ['host', 'Bizning xona', 0, []]);
  assert.deepEqual((await ask('POST', `${at}/enter`, vali)).body, { role: 'wait', state: 'opening', host: 'Ali_uz', name: 'Bizning xona', version: '1.21.1' });

  const room = rooms.get(code);
  const line = (what) => room.fetch(new Request('https://room/', { method: 'POST', headers: { 'x-visudo': encodeURIComponent(JSON.stringify(what)) } }));
  assert.equal((await line({ op: 'open', lease: 'wrong', world: 'W1' })).status, 409);
  assert.equal((await line({ op: 'open', lease: first.lease, world: 'W1' })).status, 200);
  await line({ op: 'beat', world: 'W1', players: 2 });
  const seen = (await ask('GET', at, vali)).body;
  assert.deepEqual([seen.state, seen.host, seen.players, seen.world, seen.mine], ['open', 'Ali_uz', 3, 'W1', false]);
  assert.deepEqual((await ask('POST', `${at}/enter`, vali)).body.role, 'guest');
  await line({ op: 'closed', world: 'other' });
  assert.equal((await ask('GET', at, vali)).body.state, 'open', 'an old line says nothing about the new one');
  await line({ op: 'closed', world: 'W1' });
  assert.equal((await ask('POST', `${at}/enter`, vali)).body.role, 'wait');

  const piece = new Uint8Array([1, 2, 3]);
  const [one, two] = [createHash('sha256').update('1').digest('hex'), createHash('sha256').update('2').digest('hex')];
  const files = [{ path: 'region/r.-1.0.mca', size: 5, pieces: [one] }, { path: 'level.dat', size: 1, pieces: [two] }];
  assert.deepEqual((await ask('POST', `${at}/have?lease=${first.lease}`, ali, { pieces: [one, two] })).body.missing, [one, two]);
  assert.equal((await ask('PUT', `${at}/pieces/${one}?lease=${first.lease}`, ali, piece)).status, 200);
  assert.equal((await ask('PUT', `${at}/pieces/${two}?lease=no`, vali, piece)).status, 409);
  assert.equal((await ask('POST', `${at}/save?lease=${first.lease}`, ali, { files })).status, 422, 'a piece is missing');
  assert.equal((await ask('PUT', `${at}/pieces/${two}?lease=${first.lease}`, ali, piece)).status, 200);
  for (const path of ['../level.dat', '/level.dat', 'a/../b.dat', 'datapacks/x.json', 'region/r.exe', 'a\\\\b.dat', '.hidden.dat', 'CON:.dat']) {
    assert.equal((await ask('POST', `${at}/save?lease=${first.lease}`, ali, { files: [{ path, size: 1, pieces: [one] }] })).status, 400, path);
  }
  assert.equal((await ask('POST', `${at}/save?lease=${first.lease}`, ali, { files })).body.epoch, 1);
  assert.equal((await ask('POST', `${at}/save?lease=${first.lease}`, ali, { files })).status, 409, 'the lease is given back');

  const next = (await ask('POST', `${at}/enter`, vali)).body;
  assert.deepEqual([next.role, next.epoch, next.files], ['host', 1, files]);
  assert.deepEqual((await ask('GET', `${at}/pieces/${one}`, vali)).body, piece);
  assert.equal((await ask('POST', `${at}/save?lease=${next.lease}`, vali, { files: [files[1]] })).body.epoch, 2);
  assert.equal((await ask('GET', `${at}/pieces/${one}`, vali)).status, 404, 'nobody needs it any more');

  // Somebody who never came back does not lock the room for ever.
  const lost = (await ask('POST', `${at}/enter`, ali)).body;
  room.keep('lease', { ...room.note('lease'), until: 1 });
  const taken = (await ask('POST', `${at}/enter`, vali)).body;
  assert.equal(taken.role, 'host');
  assert.equal((await ask('POST', `${at}/save?lease=${lost.lease}`, ali, { files: [files[1]] })).status, 409);
  assert.equal((await ask('POST', `${at}/leave?lease=${taken.lease}`, vali)).status, 200);
  assert.equal((await ask('GET', at, ali)).body.state, 'empty');

  assert.equal((await ask('DELETE', at, vali)).status, 403);
  assert.equal((await ask('DELETE', at, ali)).status, 200);
  assert.equal((await ask('GET', at, ali)).status, 404);
});
