#!/usr/bin/env node
/**
 * Carrega store/.env e executa um script filho (ex: install-lab.mjs).
 * Uso: node scripts/run-with-dotenv.mjs scripts/install-lab.mjs
 */
import { readFileSync, existsSync } from "node:fs";
import { spawnSync } from "node:child_process";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const storeRoot = join(dirname(fileURLToPath(import.meta.url)), "..");
const envPath = join(storeRoot, ".env");
const script = process.argv[2];
if (!script) {
  console.error("usage: run-with-dotenv.mjs <script> [args...]");
  process.exit(1);
}

const env = { ...process.env };
if (existsSync(envPath)) {
  for (const line of readFileSync(envPath, "utf8").split(/\r?\n/)) {
    const t = line.trim();
    if (!t || t.startsWith("#")) continue;
    const i = t.indexOf("=");
    if (i <= 0) continue;
    const key = t.slice(0, i).trim();
    let value = t.slice(i + 1).trim();
    if (
      (value.startsWith('"') && value.endsWith('"')) ||
      (value.startsWith("'") && value.endsWith("'"))
    ) {
      value = value.slice(1, -1);
    }
    if (env[key] == null || env[key] === "") env[key] = value;
  }
}

const r = spawnSync(
  process.execPath,
  [resolve(storeRoot, script), ...process.argv.slice(3)],
  { env, stdio: "inherit", cwd: storeRoot },
);
process.exit(r.status ?? 1);
