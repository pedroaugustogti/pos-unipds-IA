/**
 * Carrega config MCP + Postgres EverShop (sem defaults de conexão no código).
 * Fontes: config/mcp.json + config/infra.json → postgresEvershop
 */
import { existsSync } from "node:fs";
import { readFile } from "node:fs/promises";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { loadLabEnv } from "../../../lib/load-lab-env.mjs";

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
function resolveToken(envName, env = process.env) {
  if (!envName) return null;
  const v = env[String(envName)];
  return v == null || v === "" ? null : String(v);
}

/**
 * @param {object} mcp
 * @param {object} inboxPoll
 * @param {string} root
 * @param {NodeJS.ProcessEnv} [env]
 */
function loadEmailSend(mcp, inboxPoll, root, env = process.env) {
  const es = mcp.emailSend;
  if (!es) {
    throw new Error("config/mcp.json: emailSend obrigatório");
  }
  if (!es.from) throw new Error("config/mcp.json: emailSend.from obrigatório");
  if (!es.provider) {
    throw new Error("config/mcp.json: emailSend.provider obrigatório");
  }
  if (!es.outboxDir) {
    throw new Error("config/mcp.json: emailSend.outboxDir obrigatório");
  }

  const accountId =
    es.accountId ||
    inboxPoll?.cloudflare?.accountId ||
    null;
  const apiBaseUrl =
    es.apiBaseUrl ||
    inboxPoll?.cloudflare?.apiBaseUrl ||
    "https://api.cloudflare.com/client/v4";
  const tokenEnv = es.tokenEnv || inboxPoll?.auth?.envTokenVar || null;

  return {
    provider: String(es.provider),
    from: String(es.from),
    fromName: es.fromName ? String(es.fromName) : null,
    replyTo: es.replyTo ? String(es.replyTo) : null,
    accountId: accountId ? String(accountId) : null,
    apiBaseUrl: String(apiBaseUrl),
    tokenEnv: tokenEnv ? String(tokenEnv) : null,
    token: resolveToken(tokenEnv, env),
    outboxDir: resolve(root, String(es.outboxDir)),
    fallbackToFile: es.fallbackToFile !== false,
    wranglerCwd: resolve(root, "workers/email-ingress"),
  };
}

export async function loadMcpConfig(root = findLabRoot()) {
  loadLabEnv(root);
  const [mcpRaw, infraRaw, inboxPollRaw] = await Promise.all([
    readFile(join(root, "config", "mcp.json"), "utf8"),
    readFile(join(root, "config", "infra.json"), "utf8"),
    readFile(join(root, "config", "inbox-poll.json"), "utf8"),
  ]);
  const mcp = JSON.parse(mcpRaw);
  const infra = JSON.parse(infraRaw);
  const inboxPoll = JSON.parse(inboxPollRaw);
  const pg = infra.postgresEvershop;
  const inboxPg = infra.postgres;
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
  const inboxPassword = resolvePostgresPassword(inboxPg);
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
    inboxPostgres: {
      host: String(inboxPg.host),
      port: Number(inboxPg.port),
      database: String(inboxPg.database),
      user: String(inboxPg.user),
      password: inboxPassword,
      ssl: inboxPg.ssl === true ? { rejectUnauthorized: false } : false,
    },
    support: {
      deliverySlaDays: Number(mcp.support.deliverySlaDays),
    },
    emailSend: loadEmailSend(mcp, inboxPoll, root),
    smoke: mcp.smoke
      ? {
          email: String(mcp.smoke.email),
          orderId: String(mcp.smoke.orderId),
        }
      : null,
  };
}
