// Runs the Worker on this computer, with SQLite in place of D1: node server/local.mjs [port]
// For trying the launcher against it: visudo.server=http://127.0.0.1:8787
// Skins only: worlds of friends and rooms need Cloudflare's own runtime, npx wrangler dev.
import { createServer } from 'node:http';
import { DatabaseSync } from 'node:sqlite';
import { pathToFileURL } from 'node:url';
import worker from './worker.js';

class Statement {
  constructor(db, sql, values = []) {
    this.db = db;
    this.sql = sql;
    this.values = values;
  }

  bind(...values) {
    return new Statement(this.db, this.sql, values);
  }

  now() {
    const s = this.db.prepare(this.sql);
    // Numbered parameters (?1) are given once, as in D1.
    const results = s.columns().length ? s.all(...this.values) : [];
    const changes = s.columns().length ? 0 : Number(s.run(...this.values).changes);
    return { results, meta: { changes } };
  }

  async run() {
    return this.now();
  }

  async all() {
    return this.now();
  }

  async first() {
    return this.now().results[0] ?? null;
  }
}

export function database() {
  const db = new DatabaseSync(':memory:');
  return { prepare: (sql) => new Statement(db, sql), batch: async (list) => list.map((s) => s.now()) };
}

export function serve(port, env) {
  const server = createServer(async (req, res) => {
    const chunks = [];
    for await (const c of req) {
      chunks.push(c);
    }
    const request = new Request(`http://${req.headers.host}${req.url}`, {
      method: req.method,
      headers: { ...req.headers, 'cf-connecting-ip': req.socket.remoteAddress },
      body: ['GET', 'HEAD'].includes(req.method) ? undefined : Buffer.concat(chunks),
    });
    const answer = await worker.fetch(request, env);
    res.writeHead(answer.status, Object.fromEntries(answer.headers));
    res.end(Buffer.from(await answer.arrayBuffer()));
  });
  return new Promise((done) => server.listen(port, '127.0.0.1', () => done(server)));
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  const port = Number(process.argv[2] ?? 8787);
  await serve(port, { DB: database(), SESSION_SERVER: process.env.SESSION_SERVER });
  console.log(`http://127.0.0.1:${port}`);
}
