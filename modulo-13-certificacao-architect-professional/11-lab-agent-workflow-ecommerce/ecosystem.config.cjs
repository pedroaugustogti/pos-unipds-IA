/**
 * pm2: inbox poll + consume (produção on-prem, Windows-friendly).
 *   pm2 start ecosystem.config.cjs
 *   pm2 save
 *   pm2-startup install   (módulo pm2-windows-startup) ou pm2 startup
 *
 * Auth Claude (obrigatório p/ router --bare):
 *   ANTHROPIC_API_KEY no `.env` → injetado aqui no env do PM2.
 *   Login interativo Cursor/`claude /login` NÃO alimenta o consumer.
 */
const fs = require("fs");
const path = require("path");

const root = __dirname;
const logs = path.join(root, "logs");

/** Lê `.env` do lab (sem sobrescrever process.env já definido). */
function loadDotEnv(filePath) {
  const out = {};
  if (!fs.existsSync(filePath)) return out;
  for (const raw of fs.readFileSync(filePath, "utf8").split(/\r?\n/)) {
    const line = raw.trim();
    if (!line || line.startsWith("#")) continue;
    const i = line.indexOf("=");
    if (i <= 0) continue;
    const key = line.slice(0, i).trim();
    if (!/^[A-Za-z_][A-Za-z0-9_]*$/.test(key)) continue;
    let value = line.slice(i + 1).trim();
    if (
      (value.startsWith('"') && value.endsWith('"')) ||
      (value.startsWith("'") && value.endsWith("'"))
    ) {
      value = value.slice(1, -1);
    }
    out[key] = value;
  }
  return out;
}

const fileEnv = loadDotEnv(path.join(root, ".env"));
const hasApiKey = Boolean(
  process.env.ANTHROPIC_API_KEY || fileEnv.ANTHROPIC_API_KEY,
);
if (!hasApiKey) {
  console.warn(
    "[ecosystem] AVISO: ANTHROPIC_API_KEY ausente no .env — lab-inbox-consume vai falhar no boot (router --bare).",
  );
}

const sharedEnv = {
  NODE_ENV: "production",
  ...fileEnv,
};

// Overlay explícito do shell (não dumpa o env inteiro do Cursor/PM2).
for (const key of [
  "ANTHROPIC_API_KEY",
  "CLAUDE_CODE_OAUTH_TOKEN",
  "CLOUDFLARE_API_TOKEN",
  "INBOX_POSTGRES_PASSWORD",
  "EVERSHOP_POSTGRES_PASSWORD",
  "ROUTER_MODEL",
  "ROUTER_MAX_TURNS",
]) {
  if (process.env[key]) sharedEnv[key] = process.env[key];
}

module.exports = {
  apps: [
    {
      name: "lab-inbox-poll",
      cwd: root,
      script: path.join(
        root,
        ".claude/skills/inbox-sync/scripts/poll_inbox.mjs",
      ),
      interpreter: "node",
      windowsHide: true,
      autorestart: true,
      max_restarts: 20,
      min_uptime: "10s",
      kill_timeout: 10000,
      env: sharedEnv,
      error_file: path.join(logs, "inbox-poll.err.log"),
      out_file: path.join(logs, "inbox-poll.out.log"),
      merge_logs: true,
      time: true,
    },
    {
      name: "lab-inbox-consume",
      cwd: root,
      script: path.join(
        root,
        ".claude/skills/inbox-consume/scripts/consume_queue.mjs",
      ),
      interpreter: "node",
      windowsHide: true,
      autorestart: true,
      max_restarts: 20,
      min_uptime: "10s",
      kill_timeout: 30000,
      env: sharedEnv,
      error_file: path.join(logs, "inbox-consume.err.log"),
      out_file: path.join(logs, "inbox-consume.out.log"),
      merge_logs: true,
      time: true,
    },
  ],
};
