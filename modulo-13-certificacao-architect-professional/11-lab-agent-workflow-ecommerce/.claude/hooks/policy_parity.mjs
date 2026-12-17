#!/usr/bin/env node
/**
 * PostToolUse: roda o teste de paridade da política após editar policy/** ou config/**.
 *
 * Exit 2 devolve o stderr ao Claude para que ele corrija a edição.
 * Só age em Edit/Write/MultiEdit de arquivos dentro de policy/ ou config/.
 * Porta de policy_parity.py. Se o teste não puder rodar (timeout, node ausente), bloqueia:
 * uma edição de política sem verificação não deve passar.
 */
import { spawnSync } from "node:child_process";
import { block, projectRoot, readPayload, relativeInside } from "./lib/hook-io.mjs";

const WATCHED_DIRS = ["policy", "config"];
const PARITY_TEST = "mcp/test/unit/refund-policy.test.mjs";
const EDIT_TOOLS = ["Edit", "Write", "MultiEdit"];

async function main() {
  const { ok, payload } = await readPayload();
  if (!ok) return 0;
  if (!EDIT_TOOLS.includes(payload.tool_name)) return 0;

  const root = projectRoot();
  const rawPath = (payload.tool_input || {}).file_path || "";
  if (!rawPath) return 0;

  const rel = relativeInside(root, rawPath);
  if (rel === null || !WATCHED_DIRS.includes(rel.split("/", 1)[0])) return 0;

  const result = spawnSync("node", [PARITY_TEST], {
    cwd: root,
    encoding: "utf8",
    timeout: 120_000,
  });
  if (result.error || result.status !== 0) {
    const detail = result.error ? result.error.message : result.stderr || result.stdout;
    return block(
      `Teste de paridade da política falhou após editar ${rel}.\n` +
        `Corrija YAML, JSON e gate antes de seguir.\n${detail}`,
    );
  }
  return 0;
}

process.exitCode = await main();
