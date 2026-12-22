'use strict';

const crypto = require('crypto');
const express = require('express');
const { buildSystemPrompt } = require('./prompt');
const { getProvider } = require('./providers');

const MAX_MESSAGES = 40;
const MAX_MESSAGE_CHARS = 8000;
const REMEMBER_RE = /\[\[REMEMBER:\s*([\s\S]*?)\]\]/gi;

/** Constant-time comparison so the token can't be guessed by timing. */
function tokensMatch(given, expected) {
  if (!given || !expected) return false;
  const a = crypto.createHash('sha256').update(String(given)).digest();
  const b = crypto.createHash('sha256').update(String(expected)).digest();
  return crypto.timingSafeEqual(a, b);
}

/** Simple fixed-window rate limiter keyed by client IP. */
function rateLimiter(perMinute) {
  const hits = new Map();
  return (req, res, next) => {
    const now = Date.now();
    const key = req.ip || 'unknown';
    const entry = hits.get(key);
    if (!entry || now - entry.start > 60_000) {
      hits.set(key, { start: now, count: 1 });
      if (hits.size > 5000) hits.clear();
      return next();
    }
    entry.count += 1;
    if (entry.count > perMinute) {
      res.set('Retry-After', '60');
      return res.status(429).json({ error: 'Too many requests. Please wait a minute.' });
    }
    return next();
  };
}

/** Splits the model text into the spoken reply and any memories it asked to save. */
function extractMemories(text) {
  const memories = [];
  const reply = String(text || '').replace(REMEMBER_RE, (_, fact) => {
    const f = fact.trim();
    if (f) memories.push(f.slice(0, 300));
    return '';
  }).trim();
  return { reply, memories };
}

function validateMessages(messages) {
  if (!Array.isArray(messages) || messages.length === 0) return 'messages must be a non-empty array';
  if (messages.length > 200) return 'too many messages';
  for (const m of messages) {
    if (!m || (m.role !== 'user' && m.role !== 'assistant')) return 'each message needs role "user" or "assistant"';
    if (typeof m.content !== 'string' || !m.content.trim()) return 'each message needs non-empty text content';
  }
  if (messages[messages.length - 1].role !== 'user') return 'the last message must be from the user';
  return null;
}

/** Keeps the most recent turns, starting on a user turn, with alternating roles merged. */
function normaliseHistory(messages) {
  const trimmed = messages.slice(-MAX_MESSAGES).map((m) => ({
    role: m.role,
    content: m.content.slice(0, MAX_MESSAGE_CHARS),
  }));
  while (trimmed.length && trimmed[0].role !== 'user') trimmed.shift();
  const merged = [];
  for (const m of trimmed) {
    const last = merged[merged.length - 1];
    if (last && last.role === m.role) last.content += `\n${m.content}`;
    else merged.push({ ...m });
  }
  return merged;
}

function createApp(config, { fetchImpl, logger = console } = {}) {
  const app = express();
  app.disable('x-powered-by');
  app.set('trust proxy', 1); // Render / most PaaS sit behind one proxy
  app.use(express.json({ limit: '256kb' }));

  app.use((req, res, next) => {
    res.set('X-Content-Type-Options', 'nosniff');
    res.set('Cache-Control', 'no-store');
    next();
  });

  app.get('/', (req, res) => res.json({ name: 'jarvis-backend', status: 'ok' }));
  app.get('/health', (req, res) => res.json({ status: 'ok', provider: config.provider }));

  const requireToken = (req, res, next) => {
    const header = req.get('authorization') || '';
    const token = header.startsWith('Bearer ') ? header.slice(7).trim() : '';
    if (!tokensMatch(token, config.appAccessToken)) {
      return res.status(401).json({ error: 'Invalid or missing access token.' });
    }
    return next();
  };

  const limiter = rateLimiter(config.rateLimitPerMinute);

  // Lets the app's "Test connection" button confirm URL + token without spending AI credits.
  app.get('/api/ping', limiter, requireToken, (req, res) => {
    res.json({ status: 'ok', provider: config.provider, assistant: config.assistantName });
  });

  app.post('/api/chat', limiter, requireToken, async (req, res) => {
    const { messages, memories, timezone } = req.body || {};
    const problem = validateMessages(messages);
    if (problem) return res.status(400).json({ error: problem });

    const history = normaliseHistory(messages);
    if (!history.length) return res.status(400).json({ error: 'no user message found' });

    const system = buildSystemPrompt({
      assistantName: config.assistantName,
      ownerName: config.ownerName,
      memories: Array.isArray(memories) ? memories : [],
      timezone: typeof timezone === 'string' ? timezone : undefined,
    });

    const started = Date.now();
    try {
      const chat = getProvider(config.provider);
      const result = await chat({ config, system, messages: history, fetchImpl });
      const { reply, memories: newMemories } = extractMemories(result.text);
      logger.info(`[chat] ${config.provider} ${result.model} ${Date.now() - started}ms`);
      return res.json({
        reply: reply || "Sorry, I didn't catch a reply there. Could you say that again?",
        memories: newMemories,
        model: result.model,
      });
    } catch (err) {
      logger.error(`[chat] failed after ${Date.now() - started}ms: ${err.message}`);
      const status = err.status && err.status >= 400 ? err.status : 500;
      const message = status === 429
        ? 'The AI service is busy right now. Please try again shortly.'
        : status === 504
          ? 'The AI service took too long to answer. Please try again.'
          : 'The AI service is unavailable right now.';
      return res.status(status).json({ error: message });
    }
  });

  app.use((req, res) => res.status(404).json({ error: 'Not found' }));
  // eslint-disable-next-line no-unused-vars
  app.use((err, req, res, next) => {
    if (err.type === 'entity.parse.failed') return res.status(400).json({ error: 'Invalid JSON body' });
    if (err.type === 'entity.too.large') return res.status(413).json({ error: 'Request too large' });
    logger.error(err);
    return res.status(500).json({ error: 'Internal error' });
  });

  return app;
}

module.exports = { createApp, extractMemories, normaliseHistory, validateMessages, tokensMatch };
