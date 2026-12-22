'use strict';

const test = require('node:test');
const assert = require('node:assert');
const { createApp, extractMemories, normaliseHistory, validateMessages } = require('../src/app');
const { loadConfig, validateConfig } = require('../src/config');
const { buildSystemPrompt } = require('../src/prompt');

const TOKEN = 'test-token-1234567890';
const silent = { info() {}, error() {} };

function makeConfig(overrides = {}) {
  return {
    ...loadConfig({ APP_ACCESS_TOKEN: TOKEN, ANTHROPIC_API_KEY: 'sk-test', RATE_LIMIT_PER_MINUTE: '100' }),
    ...overrides,
  };
}

function fakeFetch(responder) {
  const calls = [];
  const impl = async (url, opts) => {
    calls.push({ url, opts, body: JSON.parse(opts.body) });
    const { status = 200, json } = responder(url, JSON.parse(opts.body));
    return { ok: status < 400, status, text: async () => JSON.stringify(json) };
  };
  impl.calls = calls;
  return impl;
}

async function withServer(app, fn) {
  const server = app.listen(0);
  await new Promise((r) => server.once('listening', r));
  const base = `http://127.0.0.1:${server.address().port}`;
  try { await fn(base); } finally { server.close(); }
}

test('config validation catches missing secrets', () => {
  assert.ok(validateConfig(loadConfig({})).length >= 2);
  assert.deepStrictEqual(validateConfig(makeConfig()), []);
  assert.ok(validateConfig(loadConfig({ APP_ACCESS_TOKEN: TOKEN, AI_PROVIDER: 'openai' })).some((p) => p.includes('OPENAI_API_KEY')));
});

test('extractMemories strips tags and returns facts', () => {
  const r = extractMemories('Noted, I will remember that.\n[[REMEMBER: Ian prefers tea over coffee]]');
  assert.strictEqual(r.reply, 'Noted, I will remember that.');
  assert.deepStrictEqual(r.memories, ['Ian prefers tea over coffee']);
  assert.deepStrictEqual(extractMemories('Plain answer').memories, []);
});

test('history is trimmed to start with user and merges same-role turns', () => {
  const h = normaliseHistory([
    { role: 'assistant', content: 'hi' },
    { role: 'user', content: 'a' },
    { role: 'user', content: 'b' },
  ]);
  assert.deepStrictEqual(h, [{ role: 'user', content: 'a\nb' }]);
  assert.ok(validateMessages([{ role: 'assistant', content: 'x' }]));
  assert.strictEqual(validateMessages([{ role: 'user', content: 'x' }]), null);
});

test('system prompt includes memories and spoken-style rules', () => {
  const p = buildSystemPrompt({ assistantName: 'JARVIS', memories: ['Likes jazz'], timezone: 'Africa/Nairobi' });
  assert.match(p, /Likes jazz/);
  assert.match(p, /markdown/);
  assert.match(p, /Africa\/Nairobi/);
});

test('rejects requests without a valid token', async () => {
  const app = createApp(makeConfig(), { fetchImpl: fakeFetch(() => ({ json: {} })), logger: silent });
  await withServer(app, async (base) => {
    const r1 = await fetch(`${base}/api/chat`, { method: 'POST', headers: { 'content-type': 'application/json' }, body: '{}' });
    assert.strictEqual(r1.status, 401);
    const r2 = await fetch(`${base}/api/ping`, { headers: { authorization: 'Bearer wrong' } });
    assert.strictEqual(r2.status, 401);
    const r3 = await fetch(`${base}/api/ping`, { headers: { authorization: `Bearer ${TOKEN}` } });
    assert.strictEqual(r3.status, 200);
    const health = await fetch(`${base}/health`);
    assert.strictEqual(health.status, 200);
  });
});

test('chat calls Anthropic without leaking the key and returns reply + memories', async () => {
  const fetchImpl = fakeFetch((url, body) => {
    assert.match(url, /\/v1\/messages$/);
    assert.strictEqual(body.messages[body.messages.length - 1].content, 'Remember I like tea');
    assert.match(body.system, /Already|know about the user|JARVIS/);
    return { json: { model: 'claude-test', content: [{ type: 'text', text: 'Done, sir. [[REMEMBER: User likes tea]]' }] } };
  });
  const app = createApp(makeConfig(), { fetchImpl, logger: silent });
  await withServer(app, async (base) => {
    const res = await fetch(`${base}/api/chat`, {
      method: 'POST',
      headers: { 'content-type': 'application/json', authorization: `Bearer ${TOKEN}` },
      body: JSON.stringify({ messages: [{ role: 'user', content: 'Remember I like tea' }], memories: ['Name is Ian'] }),
    });
    const json = await res.json();
    assert.strictEqual(res.status, 200);
    assert.strictEqual(json.reply, 'Done, sir.');
    assert.deepStrictEqual(json.memories, ['User likes tea']);
    assert.ok(!JSON.stringify(json).includes('sk-test'));
  });
  assert.strictEqual(fetchImpl.calls[0].opts.headers['x-api-key'], 'sk-test');
  assert.match(fetchImpl.calls[0].body.system, /Name is Ian/);
});

test('chat works with OpenAI provider', async () => {
  const fetchImpl = fakeFetch((url, body) => {
    assert.match(url, /\/v1\/chat\/completions$/);
    assert.strictEqual(body.messages[0].role, 'system');
    return { json: { model: 'gpt-test', choices: [{ message: { content: 'Hello from OpenAI' } }] } };
  });
  const config = makeConfig({ provider: 'openai', openai: { apiKey: 'sk-oa', model: 'gpt-test', baseUrl: 'https://api.openai.com' } });
  const app = createApp(config, { fetchImpl, logger: silent });
  await withServer(app, async (base) => {
    const res = await fetch(`${base}/api/chat`, {
      method: 'POST',
      headers: { 'content-type': 'application/json', authorization: `Bearer ${TOKEN}` },
      body: JSON.stringify({ messages: [{ role: 'user', content: 'Hi' }] }),
    });
    assert.strictEqual((await res.json()).reply, 'Hello from OpenAI');
  });
});

test('provider errors become friendly messages without details', async () => {
  const fetchImpl = fakeFetch(() => ({ status: 401, json: { error: { message: 'invalid x-api-key sk-test' } } }));
  const app = createApp(makeConfig(), { fetchImpl, logger: silent });
  await withServer(app, async (base) => {
    const res = await fetch(`${base}/api/chat`, {
      method: 'POST',
      headers: { 'content-type': 'application/json', authorization: `Bearer ${TOKEN}` },
      body: JSON.stringify({ messages: [{ role: 'user', content: 'Hi' }] }),
    });
    assert.strictEqual(res.status, 502);
    const json = await res.json();
    assert.ok(!JSON.stringify(json).includes('sk-test'));
  });
});

test('rate limiter returns 429 when exceeded', async () => {
  const app = createApp(makeConfig({ rateLimitPerMinute: 2 }), { fetchImpl: fakeFetch(() => ({ json: {} })), logger: silent });
  await withServer(app, async (base) => {
    const h = { authorization: `Bearer ${TOKEN}` };
    await fetch(`${base}/api/ping`, { headers: h });
    await fetch(`${base}/api/ping`, { headers: h });
    const r = await fetch(`${base}/api/ping`, { headers: h });
    assert.strictEqual(r.status, 429);
  });
});
