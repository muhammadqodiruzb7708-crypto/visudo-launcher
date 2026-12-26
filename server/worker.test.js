import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { createServer } from 'node:http';
import { after, before, test } from 'node:test';
import { deflateSync } from 'node:zlib';
import { database, serve } from './local.mjs';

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
