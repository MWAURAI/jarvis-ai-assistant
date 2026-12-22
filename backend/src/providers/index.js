'use strict';

class ProviderError extends Error {
  constructor(message, status = 502) {
    super(message);
    this.status = status;
  }
}

async function postJson(url, headers, body, timeoutMs, fetchImpl = fetch) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    const res = await fetchImpl(url, {
      method: 'POST',
      headers: { 'content-type': 'application/json', ...headers },
      body: JSON.stringify(body),
      signal: controller.signal,
    });
    const text = await res.text();
    let data = null;
    try { data = text ? JSON.parse(text) : null; } catch (_) { /* non-JSON error body */ }
    if (!res.ok) {
      const detail = (data && data.error && (data.error.message || data.error.type)) || text.slice(0, 200);
      // Never echo provider auth problems in detail to the client.
      const status = res.status === 429 ? 429 : 502;
      throw new ProviderError(`AI provider returned ${res.status}: ${detail}`, status);
    }
    return data;
  } catch (err) {
    if (err.name === 'AbortError') throw new ProviderError('AI provider timed out', 504);
    throw err;
  } finally {
    clearTimeout(timer);
  }
}

/** Anthropic Messages API */
async function chatAnthropic({ config, system, messages, fetchImpl }) {
  const data = await postJson(
    `${config.anthropic.baseUrl}/v1/messages`,
    { 'x-api-key': config.anthropic.apiKey, 'anthropic-version': '2023-06-01' },
    {
      model: config.anthropic.model,
      max_tokens: config.maxOutputTokens,
      system,
      messages: messages.map((m) => ({ role: m.role, content: m.content })),
    },
    config.requestTimeoutMs,
    fetchImpl,
  );
  const text = (data.content || [])
    .filter((b) => b.type === 'text')
    .map((b) => b.text)
    .join('')
    .trim();
  return { text, model: data.model || config.anthropic.model };
}

/** OpenAI Chat Completions API */
async function chatOpenAI({ config, system, messages, fetchImpl }) {
  const data = await postJson(
    `${config.openai.baseUrl}/v1/chat/completions`,
    { authorization: `Bearer ${config.openai.apiKey}` },
    {
      model: config.openai.model,
      max_tokens: config.maxOutputTokens,
      messages: [{ role: 'system', content: system }, ...messages],
    },
    config.requestTimeoutMs,
    fetchImpl,
  );
  const text = ((data.choices && data.choices[0] && data.choices[0].message && data.choices[0].message.content) || '').trim();
  return { text, model: data.model || config.openai.model };
}

function getProvider(name) {
  if (name === 'anthropic') return chatAnthropic;
  if (name === 'openai') return chatOpenAI;
  throw new ProviderError(`Unknown provider ${name}`, 500);
}

module.exports = { getProvider, ProviderError };
