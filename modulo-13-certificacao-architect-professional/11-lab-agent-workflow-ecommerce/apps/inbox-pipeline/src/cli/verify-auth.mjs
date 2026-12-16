#!/usr/bin/env node
/**
 * CLI do consumer: valida auth headless (claude --bare).
 * Uso: npm run inbox:auth:verify
 *
 * Router usa --bare → exige ANTHROPIC_API_KEY (login interativo não conta).
 */
import { spawnSync } from "node:child_process";
import { labRoot } from "../config/load-config.mjs";
import { loadLabEnv } from "../../../../lib/load-lab-env.mjs";

const root = labRoot;
loadLabEnv(root);

const key = process.env.ANTHROPIC_API_KEY || "";
const oauth = process.env.CLAUDE_CODE_OAUTH_TOKEN || "";

console.log(
  JSON.stringify(
    {
      cwd: root,
      hasApiKey: Boolean(key),
      apiKeyPrefix: key ? `${key.slice(0, 12)}…` : null,
      hasOauthToken: Boolean(oauth),
      note: "bare mode → só ANTHROPIC_API_KEY autentica o claude -p do consumer",
    },
    null,
    2,
  ),
);

if (!key) {
  console.error("FAIL: ANTHROPIC_API_KEY ausente no .env");
  process.exit(1);
}

const r = spawnSync(
  "claude",
  [
    "--bare",
    "-p",
    "Responda exatamente com a palavra PONG e nada mais.",
    "--model",
    "haiku",
    "--output-format",
    "text",
  ],
  {
    cwd: root,
    env: process.env,
    encoding: "utf8",
    shell: false,
    windowsHide: true,
    timeout: 90_000,
  },
);

const out = String(r.stdout || "");
const err = String(r.stderr || "");
const combined = `${out}\n${err}`;

if (/Not logged in|Please run \/login/i.test(combined)) {
  console.error("FAIL: Claude ainda pede /login — key não chegou ao CLI");
  console.error(combined.slice(0, 400));
  process.exit(1);
}

if (r.status !== 0) {
  console.error("FAIL: claude exit", r.status);
  console.error(combined.slice(0, 600));
  process.exit(1);
}

console.log("OK headless:", out.trim().slice(0, 120));
process.exit(0);
