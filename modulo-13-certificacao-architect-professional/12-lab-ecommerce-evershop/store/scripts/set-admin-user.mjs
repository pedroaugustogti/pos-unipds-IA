/**
 * Upsert admin_user + ADMIN_* em store/.env
 * Uso (cwd=store):
 *   node scripts/set-admin-user.mjs --email=... --password=...
 */
import { randomUUID } from "node:crypto";
import { readFileSync, writeFileSync } from "node:fs";
import { createRequire } from "node:module";
import path from "node:path";
import { pathToFileURL } from "node:url";
import pg from "pg";

function arg(name, fallback = "") {
  const hit = process.argv.find((a) => a.startsWith(`--${name}=`));
  return hit ? hit.slice(name.length + 3) : fallback;
}

function loadDotEnv(envPath) {
  const map = {};
  if (!readFileSync) return map;
  let raw = "";
  try {
    raw = readFileSync(envPath, "utf8");
  } catch {
    return map;
  }
  for (const line of raw.split(/\r?\n/)) {
    const m = line.match(/^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$/);
    if (!m) continue;
    let v = m[2].trim();
    if (
      (v.startsWith('"') && v.endsWith('"')) ||
      (v.startsWith("'") && v.endsWith("'"))
    ) {
      v = v.slice(1, -1);
    }
    map[m[1]] = v;
  }
  return map;
}

function upsertEnv(envPath, updates) {
  const raw = (() => {
    try {
      return readFileSync(envPath, "utf8");
    } catch {
      return "";
    }
  })();
  const lines = raw.split(/\r?\n/);
  const seen = new Set();
  const out = [];
  for (const line of lines) {
    const m = line.match(/^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=/);
    if (m && Object.prototype.hasOwnProperty.call(updates, m[1])) {
      out.push(`${m[1]}="${updates[m[1]]}"`);
      seen.add(m[1]);
    } else if (line.trim()) {
      out.push(line);
    }
  }
  for (const [k, v] of Object.entries(updates)) {
    if (!seen.has(k)) out.push(`${k}="${v}"`);
  }
  writeFileSync(envPath, `${out.join("\n")}\n`);
}

const root = process.cwd();
const envPath = path.join(root, ".env");
const env = loadDotEnv(envPath);

const email = arg("email", process.env.ADMIN_EMAIL || "admin@evershop.local");
const password = arg("password", process.env.ADMIN_PASSWORD || "");
const fullName = arg("name", process.env.ADMIN_FULLNAME || "Lab Admin");
if (!password) throw new Error("--password= required");

const require = createRequire(import.meta.url);
const evershopRoot = path.dirname(
  require.resolve("@evershop/evershop/package.json"),
);
const { hashPassword } = await import(
  pathToFileURL(path.join(evershopRoot, "dist/lib/util/passwordHelper.js")).href,
);
const hash = hashPassword(password);

const pool = new pg.Pool({
  host: env.DB_HOST || "localhost",
  port: Number(env.DB_PORT || 5435),
  user: env.DB_USER || "evershop",
  password: env.DB_PASSWORD,
  database: env.DB_NAME || "evershop",
});

const existing = await pool.query(
  `SELECT admin_user_id FROM admin_user WHERE email = $1`,
  [email],
);

if (existing.rowCount) {
  await pool.query(
    `UPDATE admin_user SET password = $1, full_name = $2, status = true WHERE email = $3`,
    [hash, fullName, email],
  );
  console.log(`UPDATED ${email}`);
} else {
  await pool.query(
    `INSERT INTO admin_user (uuid, status, email, password, full_name, created_at, updated_at)
     VALUES ($1, true, $2, $3, $4, NOW(), NOW())`,
    [randomUUID(), email, hash, fullName],
  );
  console.log(`CREATED ${email}`);
}

const all = await pool.query(`SELECT email, status FROM admin_user ORDER BY email`);
await pool.end();
console.log(all.rows);

upsertEnv(envPath, {
  ADMIN_EMAIL: email,
  ADMIN_PASSWORD: password,
  ADMIN_FULLNAME: fullName,
});
console.log("store/.env ADMIN_* updated");
