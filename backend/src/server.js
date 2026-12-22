'use strict';

const fs = require('fs');
const path = require('path');
const { loadConfig, validateConfig } = require('./config');
const { createApp } = require('./app');

// Minimal .env loader for local development (no extra dependency).
const envFile = path.join(__dirname, '..', '.env');
if (fs.existsSync(envFile)) {
  for (const line of fs.readFileSync(envFile, 'utf8').split(/\r?\n/)) {
    const m = line.match(/^\s*([A-Z0-9_]+)\s*=\s*(.*)\s*$/);
    if (m && process.env[m[1]] === undefined) process.env[m[1]] = m[2].replace(/^['"]|['"]$/g, '');
  }
}

const config = loadConfig();
const problems = validateConfig(config);
if (problems.length) {
  console.error('JARVIS backend is not configured correctly:');
  problems.forEach((p) => console.error(`  - ${p}`));
  console.error('See backend/.env.example and docs/BACKEND_DEPLOY.md');
  process.exit(1);
}

const app = createApp(config);
app.listen(config.port, () => {
  console.log(`JARVIS backend listening on port ${config.port} using ${config.provider}`);
});
