/**
 * Resolve senha Postgres só via env (passwordEnv). Nunca ler password do JSON.
 */
import { loadLabEnv } from "./load-lab-env.mjs";

/**
 * @param {Record<string, unknown>} pg
 * @param {NodeJS.ProcessEnv} [env]
 */
export function resolvePostgresPassword(pg, env = process.env) {
  if (!pg || typeof pg !== "object") {
    throw new Error("bloco postgres inválido");
  }
  if (Object.prototype.hasOwnProperty.call(pg, "password")) {
    throw new Error(
      "config/infra.json não pode ter password em plaintext — use passwordEnv + .env",
    );
  }
  const key = pg.passwordEnv ? String(pg.passwordEnv) : "";
  if (!key) {
    throw new Error("postgres.*.passwordEnv obrigatório em config/infra.json");
  }
  const fromEnv = env[key];
  if (fromEnv == null || String(fromEnv) === "") {
    throw new Error(`${key} ausente/vazio no .env (ou process.env)`);
  }
  return String(fromEnv);
}

/**
 * @param {Record<string, unknown>} pg
 * @param {NodeJS.ProcessEnv} [env]
 */
export function withResolvedPassword(pg, env = process.env) {
  return {
    ...pg,
    host: String(pg.host),
    port: Number(pg.port),
    database: String(pg.database),
    user: String(pg.user),
    password: resolvePostgresPassword(pg, env),
    ssl: pg.ssl === true,
  };
}

/**
 * @param {Record<string, unknown>} pg
 */
export function postgresConnectionString(pg) {
  const ssl = pg.ssl ? "?sslmode=require" : "";
  return `postgresql://${encodeURIComponent(pg.user)}:${encodeURIComponent(String(pg.password))}@${pg.host}:${pg.port}/${pg.database}${ssl}`;
}

/**
 * Carrega .env do lab e devolve bloco postgres com senha resolvida.
 * @param {string} root
 * @param {Record<string, unknown>} pg
 */
export function resolvePgFromLab(root, pg) {
  loadLabEnv(root);
  return withResolvedPassword(pg);
}
