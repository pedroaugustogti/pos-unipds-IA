import { existsSync, readFileSync } from "node:fs";
import { join } from "node:path";

/**
 * Carrega `.env` do lab para process.env (não sobrescreve env já definido).
 * @param {string} root
 */
export function loadLabEnv(root) {
  const file = join(root, ".env");
  if (!existsSync(file)) return { loaded: false, applied: 0 };

  let applied = 0;
  for (const raw of readFileSync(file, "utf8").split(/\r?\n/)) {
    const line = raw.trim();
    if (!line || line.startsWith("#")) continue;
    const i = line.indexOf("=");
    if (i <= 0) continue;
    const key = line.slice(0, i).trim();
    if (!/^[A-Za-z_][A-Za-z0-9_]*$/.test(key)) continue;
    let value = line.slice(i + 1).trim();
    if (
      (value.startsWith('"') && value.endsWith('"')) ||
      (value.startsWith("'") && value.endsWith("'"))
    ) {
      value = value.slice(1, -1);
    }
    if (process.env[key] == null || process.env[key] === "") {
      process.env[key] = value;
      applied += 1;
    }
  }
  return { loaded: true, applied };
}
