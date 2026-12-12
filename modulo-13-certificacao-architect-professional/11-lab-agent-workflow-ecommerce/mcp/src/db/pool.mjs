/**
 * Pool Postgres EverShop — credenciais só via loadMcpConfig (infra.json).
 */
import pg from "pg";

const { Pool } = pg;

/** @type {import('pg').Pool | null} */
let pool = null;

/** @type {Awaited<ReturnType<typeof import('../config/load-config.mjs').loadMcpConfig>> | null} */
let cachedConfig = null;

/**
 * @param {Awaited<ReturnType<typeof import('../config/load-config.mjs').loadMcpConfig>>} [config]
 */
export function initEvershopPool(config) {
  if (config) cachedConfig = config;
  if (!cachedConfig?.postgres) {
    throw new Error("initEvershopPool: chame com config de loadMcpConfig primeiro");
  }
  if (!pool) {
    const c = cachedConfig.postgres;
    pool = new Pool({
      host: c.host,
      port: c.port,
      user: c.user,
      password: c.password,
      database: c.database,
      ssl: c.ssl,
      max: c.max,
      idleTimeoutMillis: c.idleTimeoutMillis,
    });
  }
  return pool;
}

export function getEvershopPool() {
  if (!pool) {
    throw new Error(
      "Pool EverShop não inicializado — server/smoke devem chamar initEvershopPool(config)",
    );
  }
  return pool;
}

export async function closeEvershopPool() {
  if (pool) {
    await pool.end();
    pool = null;
  }
  cachedConfig = null;
}
