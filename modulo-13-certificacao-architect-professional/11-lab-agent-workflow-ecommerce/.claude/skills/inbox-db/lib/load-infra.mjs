import { readFile } from "node:fs/promises";
import { join, dirname } from "node:path";
import { fileURLToPath } from "node:url";

const skillRoot = join(dirname(fileURLToPath(import.meta.url)), "..");
const labRoot = join(skillRoot, "../../..");

export async function loadInfraConfig(root = labRoot) {
  const configPath = join(root, "config", "infra.json");
  const config = JSON.parse(await readFile(configPath, "utf8"));
  return { root, config, configPath };
}

export function resolveLabPath(root, relativePath) {
  return join(root, relativePath);
}

export function postgresConnectionString(pg) {
  const ssl = pg.ssl ? "?sslmode=require" : "";
  return `postgresql://${encodeURIComponent(pg.user)}:${encodeURIComponent(pg.password)}@${pg.host}:${pg.port}/${pg.database}${ssl}`;
}
