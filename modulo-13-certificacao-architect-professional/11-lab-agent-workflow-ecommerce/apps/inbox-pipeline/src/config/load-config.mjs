import { readFile } from "node:fs/promises";
import { join, dirname } from "node:path";
import { fileURLToPath } from "node:url";
import { loadLabEnv } from "../../../../lib/load-lab-env.mjs";

const appRoot = join(dirname(fileURLToPath(import.meta.url)), "../..");
export const labRoot = join(appRoot, "../..");

export async function loadPipelineConfig(root = labRoot) {
  loadLabEnv(root);
  const [inboxPoll, infra] = await Promise.all([
    readFile(join(root, "config", "inbox-poll.json"), "utf8").then(JSON.parse),
    readFile(join(root, "config", "infra.json"), "utf8").then(JSON.parse),
  ]);
  return { root, inboxPoll, infra };
}

export function postgresConnectionString(pg) {
  const ssl = pg.ssl ? "?sslmode=require" : "";
  return `postgresql://${encodeURIComponent(pg.user)}:${encodeURIComponent(pg.password)}@${pg.host}:${pg.port}/${pg.database}${ssl}`;
}

export function resolveLabPath(root, relativePath) {
  return join(root, relativePath);
}
