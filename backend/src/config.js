'use strict';

/**
 * Reads configuration from environment variables.
 * Nothing secret is ever hard-coded here: set values in the host's
 * environment (Render dashboard, .env file for local runs, Docker -e ...).
 */
function loadConfig(env = process.env) {
  const provider = (env.AI_PROVIDER || 'anthropic').toLowerCase().trim();

  return {
    port: parseInt(env.PORT || '8080', 10),
    provider,
    appAccessToken: env.APP_ACCESS_TOKEN || '',
    anthropic: {
      apiKey: env.ANTHROPIC_API_KEY || '',
      model: env.ANTHROPIC_MODEL || 'claude-sonnet-5-5',
      baseUrl: env.ANTHROPIC_BASE_URL || 'https://api.anthropic.com',
    },
    openai: {
      apiKey: env.OPENAI_API_KEY || '',
      model: env.OPENAI_MODEL || 'gpt-4o-mini',
      baseUrl: env.OPENAI_BASE_URL || 'https://api.openai.com',
    },
    maxOutputTokens: parseInt(env.MAX_OUTPUT_TOKENS || '600', 10),
    assistantName: env.ASSISTANT_NAME || 'JARVIS',
    ownerName: env.OWNER_NAME || '',
    rateLimitPerMinute: parseInt(env.RATE_LIMIT_PER_MINUTE || '30', 10),
    requestTimeoutMs: parseInt(env.AI_TIMEOUT_MS || '60000', 10),
  };
}

function validateConfig(config) {
  const problems = [];
  if (!config.appAccessToken || config.appAccessToken.length < 16) {
    problems.push('APP_ACCESS_TOKEN must be set to a random string of at least 16 characters.');
  }
  if (!['anthropic', 'openai'].includes(config.provider)) {
    problems.push(`AI_PROVIDER must be "anthropic" or "openai" (got "${config.provider}").`);
  }
  if (config.provider === 'anthropic' && !config.anthropic.apiKey) {
    problems.push('ANTHROPIC_API_KEY is required when AI_PROVIDER=anthropic.');
  }
  if (config.provider === 'openai' && !config.openai.apiKey) {
    problems.push('OPENAI_API_KEY is required when AI_PROVIDER=openai.');
  }
  return problems;
}

module.exports = { loadConfig, validateConfig };
