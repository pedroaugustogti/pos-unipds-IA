/**
 * Gera nova ADMIN_PASSWORD, grava em store/.env e atualiza admin_user.
 * Uso: node scripts/run-with-dotenv.mjs scripts/reset-admin-password.mjs
 *   ou: node scripts/reset-admin-password.mjs
 */
import { randomBytes } from "node:crypto";
import { readFileSync, writeFileSync } from "node:fs";
import { createRequire } from "node:module";
import path from "node:path";
import { pathToFileURL } from "node:url";
import pg from "pg";
import { loadLabEnv } from "../../../11-lab-agent-workflow-ecommerce/lib/load-lab-env.mjs";

const storeRoot = path.resolve(path.dirname(pathToFileURL(import.meta.url).pathname.replace(/^\/([A-Za-z]:)/, "$1")), "..");
// Windows path from fileURL can be odd; use relative from cwd when run from store
const root = process.cwd();
const envPath = path.join(root, ".env");

// load DB_* from .env into process.env
try {
  const { loadLabEnv: load } = await import(
    pathToFileURL(
      path.resolve(root, "../../11-lab-agent-workflow-ecommerce/lib/load-lab-env.mjs"),
    ).href
  );
  load(root);
} catch {
  for (const line of readFileSync(envPath, "utf8").split(/\r?\n/)) {
    const m = line.match(/^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$/);
    if (!m) continue;
    let v = m[2].trim();
    if (
      (v.startsWith('"') && v.endsWith('"')) ||
      (v.startsWith("'") && v.endsWith("'"))
    ) {
      v = v.slice(1, -1);
    }
    if (!process.env[m[1]]) process.env[m[1]] = v;
  }
}

const require = createRequire(import.meta.url);
const evershopRoot = path.dirname(require.resolve("@evershop/evershop/package.json"));
const { hashPassword } = await import(
  pathToFileURL(path.join(evershopRoot, "dist/lib/util/passwordHelper.js")).href,
);

const email = process.env.ADMIN_EMAIL || "admin@evershop.local";
const password = randomBytes(18).toString("base64url");
const hash = hashPassword(password);

let raw = readFileSync(envPath, "utf8");
const kept = raw
  .split(/\r?\n/)
  .filter((l) => l.trim() && !/^ADMIN_EMAIL=/.test(l) && !/^ADMIN_PASSWORD=/.test(l) && !/^ADMIN_FULLNAME=/.test(l));
kept.push(`ADMIN_EMAIL="${email}"`);
kept.push(`ADMIN_PASSWORD="${password}"`);
kept.push(`ADMIN_FULLNAME="Lab Admin"`);
writeFileSync(envPath, `${kept.join("\n")}\n`);

const pool = new pg.Pool({
  host: process.env.DB_HOST || "localhost",
  port: Number(process.env.DB_PORT || 5435),
  user: process.env.DB_USER || "evershop",
  password: process.env.DB_PASSWORD,
  database: process.env.DB_NAME || "evershop",
});
const r = await pool.query(
  `UPDATE admin_user SET password = $1 WHERE email = $2 RETURNING email`,
  [hash, email],
);
await pool.end();
if (!r.rowCount) throw new Error(`admin_user not found: ${email}`);
console.log(`OK ${r.rows[0].email}`);
console.log(`ADMIN_PASSWORD=${password}`);
