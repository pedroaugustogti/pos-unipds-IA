#!/usr/bin/env node
/**
 * Acrescenta eventos de hook em data/audit/hooks.jsonl (best-effort). Porta de log_event.mjs (lab 11).
 * Grava só metadados do evento (nome, tool, matcher). Nunca grava o input da tool.
 */
import { resolve } from "node:path";
import { appendJsonl, projectRoot, readPayload } from "./lib/hook-io.mjs";

async function main() {
  const { payload } = await readPayload();
  const out = resolve(projectRoot(), "data", "audit", "hooks.jsonl");
  appendJsonl(out, {
    ts: new Date().toISOString(),
    event: payload.hook_event_name || payload.event || null,
    tool: payload.tool_name ?? null,
    matcher: payload.matcher ?? null,
  });
  return 0;
}

try {
  process.exitCode = await main();
} catch {
  // best-effort: falha de log não bloqueia a tool
  process.exitCode = 0;
}
