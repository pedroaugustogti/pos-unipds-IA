import { readFile } from "node:fs/promises";
import { join, dirname } from "node:path";
import { fileURLToPath } from "node:url";
import { loadLabEnv } from "../../../../lib/load-lab-env.mjs";
import {
  postgresConnectionString,
  withResolvedPassword,
} from "../../../../lib/resolve-pg.mjs";

const appRoot = join(dirname(fileURLToPath(import.meta.url)), "../..");
export const labRoot = join(appRoot, "../..");

export { postgresConnectionString };

export async function loadPipelineConfig(root = labRoot) {
  loadLabEnv(root);
  const [inboxPoll, infraRaw] = await Promise.all([
    readFile(join(root, "config", "inbox-poll.json"), "utf8").then(JSON.parse),
    readFile(join(root, "config", "infra.json"), "utf8").then(JSON.parse),
  ]);
  const infra = {
    ...infraRaw,
    postgres: withResolvedPassword(infraRaw.postgres),
    postgresObs: withResolvedPassword(
      infraRaw.postgresObs || {
        ...infraRaw.postgres,
        database: "ecommerce_obs",
        passwordEnv: infraRaw.postgres.passwordEnv,
      },
    ),
    postgresEvershop: withResolvedPassword(infraRaw.postgresEvershop),
  };
  return { root, inboxPoll, infra };
}

export function resolveLabPath(root, relativePath) {
  return join(root, relativePath);
}
