#!/usr/bin/env node
/**
 * PostToolUse: roda o typecheck do sdk/ depois de editar um arquivo .ts em sdk/.
 *
 * Exit 2 devolve o stderr ao Claude para que ele corrija a edição.
 * Porta de sdk_typecheck.py. Se o typecheck não puder rodar (timeout, npx ausente), bloqueia.
 */
import { spawnSync } from "node:child_process";
import { block, projectRoot, readPayload, relativeInside } from "./lib/hook-io.mjs";

const EDIT_TOOLS = ["Edit", "Write", "MultiEdit"];
const TYPECHECK_CMD = "npx tsc -p sdk/tsconfig.json --noEmit";

async function main() {
  const { ok, payload } = await readPayload();
  if (!ok) return 0;
  if (!EDIT_TOOLS.includes(payload.tool_name)) return 0;

  const root = projectRoot();
  const rawPath = (payload.tool_input || {}).file_path || "";
  if (!rawPath) return 0;

  const rel = relativeInside(root, rawPath);
  if (rel === null || !(rel.startsWith("sdk/") && rel.endsWith(".ts"))) return 0;

  // shell: true → no Windows o npx é um .cmd; a string evita o aviso DEP0190 de args com shell.
  const result = spawnSync(TYPECHECK_CMD, {
    cwd: root,
    encoding: "utf8",
    timeout: 180_000,
    shell: true,
  });
  if (result.error || result.status !== 0) {
    const detail = result.error ? result.error.message : result.stdout || result.stderr;
    return block(`Typecheck do sdk/ falhou após editar ${rel}.\n${detail}`);
  }
  return 0;
}

process.exitCode = await main();
