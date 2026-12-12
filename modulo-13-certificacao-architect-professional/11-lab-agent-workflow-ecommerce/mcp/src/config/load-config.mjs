/**
 * Carrega config MCP + Postgres EverShop (sem defaults de conexão no código).
 * Fontes: config/mcp.json + config/infra.json → postgresEvershop
 */
import { existsSync } from "node:fs";
import { readFile } from "node:fs/promises";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const REQUIRED_PG = ["host", "port", "database", "user"];

/**
 * Sobe diretórios até achar lab root (config/infra.json + config/mcp.json).
 * @param {string} [startDir]
 */
export function findLabRoot(startDir = dirname(fileURLToPath(import.meta.url))) {
  let dir = resolve(startDir);
  for (;;) {
    if (
      existsSync(join(dir, "config", "infra.json")) &&
      existsSync(join(dir, "config", "mcp.json"))
    ) {
      return dir;
    }
    const parent = dirname(dir);
    if (parent === dir) {
      throw new Error(
        "Lab root não encontrado (esperado config/infra.json + config/mcp.json)",
      );
    }
    dir = parent;
  }
}

/**
 * @param {Record<string, unknown>} pg
 * @param {NodeJS.ProcessEnv} [env]
 */
export function resolvePostgresPassword(pg, env = process.env) {
  if (pg.passwordEnv) {
    const key = String(pg.passwordEnv);
    const fromEnv = env[key];
    if (fromEnv == null || fromEnv === "") {
      throw new Error(
        `postgresEvershop.passwordEnv=${key} definido, mas env ausente/vazio`,
      );
    }
    return fromEnv;
  }
  if (pg.password == null || pg.password === "") {
    throw new Error(
      "postgresEvershop exige password em config/infra.json ou passwordEnv",
    );
  }
  return String(pg.password);
}

/**
 * @param {Record<string, unknown>} pg
 */
function assertPostgresEvershop(pg) {
  if (!pg || typeof pg !== "object") {
    throw new Error("config/infra.json: postgresEvershop obrigatório");
  }
  for (const key of REQUIRED_PG) {
    if (pg[key] == null || pg[key] === "") {
      throw new Error(`config/infra.json postgresEvershop.${key} obrigatório`);
    }
  }
}

/**
 * @param {string} [root]
 */
export async function loadMcpConfig(root = findLabRoot()) {
  const [mcpRaw, infraRaw] = await Promise.all([
    readFile(join(root, "config", "mcp.json"), "utf8"),
    readFile(join(root, "config", "infra.json"), "utf8"),
  ]);
  const mcp = JSON.parse(mcpRaw);
  const infra = JSON.parse(infraRaw);
  const pg = infra.postgresEvershop;
  assertPostgresEvershop(pg);

  if (!mcp.server?.name || !mcp.server?.version) {
    throw new Error("config/mcp.json: server.name e server.version obrigatórios");
  }
  if (!mcp.paths?.auditDir) {
    throw new Error("config/mcp.json: paths.auditDir obrigatório");
  }
  if (mcp.support?.deliverySlaDays == null) {
    throw new Error("config/mcp.json: support.deliverySlaDays obrigatório");
  }

  const password = resolvePostgresPassword(pg);
  const pool = mcp.pool || {};

  return {
    root,
    server: {
      name: String(mcp.server.name),
      version: String(mcp.server.version),
    },
    paths: {
      auditDir: resolve(root, String(mcp.paths.auditDir)),
    },
    postgres: {
      host: String(pg.host),
      port: Number(pg.port),
      database: String(pg.database),
      user: String(pg.user),
      password,
      ssl: pg.ssl === true ? { rejectUnauthorized: false } : false,
      max: Number(pool.max ?? 5),
      idleTimeoutMillis: Number(pool.idleTimeoutMillis ?? 30_000),
    },
    support: {
      deliverySlaDays: Number(mcp.support.deliverySlaDays),
    },
    smoke: mcp.smoke
      ? {
          email: String(mcp.smoke.email),
          orderId: String(mcp.smoke.orderId),
        }
      : null,
  };
}
