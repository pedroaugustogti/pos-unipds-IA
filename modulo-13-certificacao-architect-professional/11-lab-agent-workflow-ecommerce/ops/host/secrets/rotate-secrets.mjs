#!/usr/bin/env node
/**
 * Rotaciona senhas locais (PG + admin + customer E2E) nos .env gitignored.
 * Não toca ANTHROPIC_API_KEY / CLOUDFLARE_API_TOKEN (dashboard).
 * Uso: node ops/host/secrets/rotate-secrets.mjs
 */
import { existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { randomBytes } from "node:crypto";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const lab11 = join(dirname(fileURLToPath(import.meta.url)), "../../..");
const lab12 = join(lab11, "../12-lab-ecommerce-evershop");

const g = (n = 32) => randomBytes(n).toString("base64url");
const secrets = {
  INBOX_POSTGRES_PASSWORD: g(),
  EVERSHOP_POSTGRES_PASSWORD: g(),
  ADMIN_PASSWORD: g(24),
  EVERSHOP_CUSTOMER_PASSWORD: g(18),
};

/**
 * @param {string} path
 * @param {Record<string, string>} updates
 */
function upsertEnv(path, updates) {
  const lines = existsSync(path)
    ? readFileSync(path, "utf8").split(/\r?\n/)
    : [];
  /** @type {Map<string, string>} */
  const map = new Map();
  /** @type {Array<{type:'raw',raw:string}|{type:'key',key:string}>} */
  const order = [];
  for (const raw of lines) {
    if (!raw.trim() || raw.trim().startsWith("#")) {
      order.push({ type: "raw", raw });
      continue;
    }
    const i = raw.indexOf("=");
    if (i <= 0) {
      order.push({ type: "raw", raw });
      continue;
    }
    const k = raw.slice(0, i).trim();
    map.set(k, raw.slice(i + 1));
    order.push({ type: "key", key: k });
  }
  for (const [k, v] of Object.entries(updates)) {
    if (!map.has(k)) order.push({ type: "key", key: k });
    map.set(k, v);
  }
  const seen = new Set();
  const out = [];
  for (const item of order) {
    if (item.type === "raw") {
      out.push(item.raw);
      continue;
    }
    if (seen.has(item.key)) continue;
    seen.add(item.key);
    out.push(`${item.key}=${map.get(item.key)}`);
  }
  writeFileSync(path, `${out.join("\n").replace(/\n+$/, "")}\n`, "utf8");
}

upsertEnv(join(lab11, ".env"), {
  POSTGRES_USER: "lab",
  POSTGRES_PORT: "5434",
  POSTGRES_DB: "ecommerce_inbox",
  INBOX_POSTGRES_PASSWORD: secrets.INBOX_POSTGRES_PASSWORD,
  EVERSHOP_POSTGRES_PASSWORD: secrets.EVERSHOP_POSTGRES_PASSWORD,
  EVERSHOP_CUSTOMER_PASSWORD: secrets.EVERSHOP_CUSTOMER_PASSWORD,
});

upsertEnv(join(lab12, ".env"), {
  POSTGRES_PORT: "5435",
  POSTGRES_USER: "evershop",
  POSTGRES_PASSWORD: secrets.EVERSHOP_POSTGRES_PASSWORD,
  POSTGRES_DB: "evershop",
});

upsertEnv(join(lab12, "store", ".env"), {
  DB_HOST: '"localhost"',
  DB_PORT: '"5435"',
  DB_NAME: '"evershop"',
  DB_USER: '"evershop"',
  DB_PASSWORD: `"${secrets.EVERSHOP_POSTGRES_PASSWORD}"`,
  DB_SSLMODE: '"disable"',
  PORT: "3001",
  ADMIN_EMAIL: "admin@evershop.local",
  ADMIN_PASSWORD: secrets.ADMIN_PASSWORD,
});

const dataDir = join(lab11, "data");
if (!existsSync(dataDir)) mkdirSync(dataDir, { recursive: true });
writeFileSync(
  join(dataDir, ".secrets-rotated"),
  `${new Date().toISOString()}\nkeys=${Object.keys(secrets).join(",")}\n`,
  "utf8",
);

console.log(
  JSON.stringify({
    ok: true,
    rotated: Object.keys(secrets),
    apiTokens: "unchanged_rotate_in_dashboard",
    adminEmail: "admin@evershop.local",
    hint: "senhas só nos .env gitignored",
  }),
);
