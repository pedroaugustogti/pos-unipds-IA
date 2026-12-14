import { readFile } from "node:fs/promises";
import { join, dirname } from "node:path";
import { fileURLToPath } from "node:url";
import { loadLabEnv } from "../../../../lib/load-lab-env.mjs";
import {
  postgresConnectionString,
  withResolvedPassword,
} from "../../../../lib/resolve-pg.mjs";

const skillRoot = join(dirname(fileURLToPath(import.meta.url)), "..");
const labRoot = join(skillRoot, "../../..");

export { postgresConnectionString };

export async function loadInfraConfig(root = labRoot) {
  loadLabEnv(root);
  const configPath = join(root, "config", "infra.json");
  const raw = JSON.parse(await readFile(configPath, "utf8"));
  const config = {
    ...raw,
    postgres: withResolvedPassword(raw.postgres),
    postgresObs: withResolvedPassword(
      raw.postgresObs || {
        ...raw.postgres,
        database: "ecommerce_obs",
        passwordEnv: raw.postgres.passwordEnv,
      },
    ),
    postgresEvershop: withResolvedPassword(raw.postgresEvershop),
  };
  return { root, config, configPath };
}

export function resolveLabPath(root, relativePath) {
  return join(root, relativePath);
}
