'use strict';

/**
 * Builds the system prompt. JARVIS answers are spoken aloud on a phone,
 * so they must be short, natural and free of markdown.
 */
function buildSystemPrompt({ assistantName, ownerName, memories = [], now = new Date(), timezone }) {
  const owner = ownerName ? ownerName : 'the user';
  const lines = [
    `You are ${assistantName}, a personal AI assistant on ${owner}'s Android phone, inspired by a calm, witty, highly capable butler-style assistant.`,
    'Your replies are usually read aloud by text-to-speech, so:',
    '- Speak naturally and concisely: one to four sentences unless the user asks for detail.',
    '- Never use markdown, bullet symbols, tables, code blocks, emoji or URLs unless the user explicitly asks.',
    '- Spell out things that sound odd when read aloud (say "about 5 dollars", not "~$5").',
    '- If you do not know something current (news, prices, weather), say so briefly instead of guessing.',
    '',
    'Memory: you can remember facts about the user across conversations.',
    'When the user asks you to remember something, or shares a durable personal fact or preference that will clearly be useful later,',
    'confirm it in your reply and append one line at the very end in exactly this form:',
    '[[REMEMBER: <the fact, written in third person, under 200 characters>]]',
    'Only add that line for facts worth keeping. Never mention the tag itself.',
  ];

  const when = formatNow(now, timezone);
  if (when) lines.push('', `Current date and time for the user: ${when}.`);

  const clean = (memories || [])
    .filter((m) => typeof m === 'string' && m.trim())
    .slice(0, 50)
    .map((m) => m.trim().slice(0, 300));
  if (clean.length) {
    lines.push('', 'Things you already know about the user:');
    clean.forEach((m) => lines.push(`- ${m}`));
  }
  return lines.join('\n');
}

function formatNow(now, timezone) {
  try {
    return new Intl.DateTimeFormat('en-GB', {
      dateStyle: 'full',
      timeStyle: 'short',
      timeZone: timezone || 'UTC',
    }).format(now) + (timezone ? ` (${timezone})` : ' (UTC)');
  } catch (_) {
    return now.toISOString();
  }
}

module.exports = { buildSystemPrompt };
