/**
 * Non-interactive EverShop install (Windows-friendly).
 * Mirrors `evershop install` without enquirer prompts.
 */
import { mkdir, writeFile } from 'fs/promises';
import path from 'path';
import { fileURLToPath, pathToFileURL } from 'url';
import { createRequire } from 'module';
import {
  commit,
  execute,
  insertOnUpdate,
  rollback,
  startTransaction
} from '@evershop/postgres-query-builder';
import { Pool } from 'pg';

const require = createRequire(import.meta.url);
const evershopRoot = path.dirname(
  require.resolve('@evershop/evershop/package.json')
);
const toUrl = (p) => pathToFileURL(p).href;

const { hashPassword } = await import(
  toUrl(path.join(evershopRoot, 'dist/lib/util/passwordHelper.js'))
);
const { migrate } = await import(
  toUrl(path.join(evershopRoot, 'dist/bin/lib/bootstrap/migrate.js'))
);
const { getCoreModules } = await import(
  toUrl(path.join(evershopRoot, 'dist/bin/lib/loadModules.js'))
);

function requireEnv(name) {
  const v = process.env[name];
  if (v == null || String(v).trim() === '') {
    throw new Error(`${name} obrigatório no store/.env (sem fallback no código)`);
  }
  return String(v);
}

const cfg = {
  host: process.env.DB_HOST || 'localhost',
  port: Number(process.env.DB_PORT || 5435),
  user: process.env.DB_USER || 'evershop',
  password: requireEnv('DB_PASSWORD'),
  database: process.env.DB_NAME || 'evershop',
  max: 10,
  idleTimeoutMillis: 30000
};

const admin = {
  email: process.env.ADMIN_EMAIL || 'admin@evershop.local',
  password: requireEnv('ADMIN_PASSWORD'),
  fullName: process.env.ADMIN_FULLNAME || 'Lab Admin'
};

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');

let pool = new Pool({ ...cfg, ssl: true });
let sslMode = 'require';
try {
  await pool.query('SELECT 1');
} catch (e) {
  if (String(e.message).includes('does not support SSL')) {
    await pool.end();
    pool = new Pool({ ...cfg, ssl: false });
    sslMode = 'disable';
  } else {
    console.error(e);
    process.exit(1);
  }
}

const { rows } = await execute(pool, 'SHOW SERVER_VERSION;');
console.log('Postgres', rows[0].server_version);

await writeFile(
  path.join(root, '.env'),
  `DB_HOST="${cfg.host}"
DB_PORT="${cfg.port}"
DB_NAME="${cfg.database}"
DB_USER="${cfg.user}"
DB_PASSWORD="${cfg.password}"
DB_SSLMODE="${sslMode}"
`
);

await mkdir(path.join(root, 'media'), { recursive: true });
await mkdir(path.join(root, 'public'), { recursive: true });

const connection = await pool.connect();
await startTransaction(connection);
try {
  await execute(
    connection,
    `CREATE TABLE IF NOT EXISTS "admin_user" (
      "admin_user_id" INT GENERATED ALWAYS AS IDENTITY (START WITH 1 INCREMENT BY 1) PRIMARY KEY,
      "uuid" UUID NOT NULL DEFAULT gen_random_uuid (),
      "status" boolean NOT NULL DEFAULT TRUE,
      "email" varchar NOT NULL,
      "password" varchar NOT NULL,
      "full_name" varchar DEFAULT NULL,
      "created_at" TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
      "updated_at" TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
      CONSTRAINT "ADMIN_USER_EMAIL_UNIQUE" UNIQUE ("email"),
      CONSTRAINT "ADMIN_USER_UUID_UNIQUE" UNIQUE ("uuid")
    );`
  );
  await insertOnUpdate('admin_user', ['email'])
    .given({
      status: 1,
      email: admin.email,
      password: hashPassword(admin.password),
      full_name: admin.fullName
    })
    .execute(connection);

  await migrate(getCoreModules(), connection);
  await commit(connection);
  console.log('Install OK — admin:', admin.email);
} catch (e) {
  try {
    await rollback(connection);
  } catch {
    /* migrate may already release */
  }
  console.error(e);
  process.exit(1);
} finally {
  await pool.end();
}
