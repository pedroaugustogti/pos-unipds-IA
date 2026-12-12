import { readFile } from "node:fs/promises";
import { join, dirname } from "node:path";
import { fileURLToPath } from "node:url";

const skillRoot = join(dirname(fileURLToPath(import.meta.url)), "..");
const labRoot = join(skillRoot, "../../..");

/**
 * @returns {Promise<{ root: string, config: object }>}
 */
export async function loadInboxPollConfig(root = labRoot) {
  const configPath = join(root, "config", "inbox-poll.json");
  const config = JSON.parse(await readFile(configPath, "utf8"));
  return { root, config, configPath };
}

export function resolveLabPath(root, relativePath) {
  return join(root, relativePath);
}
