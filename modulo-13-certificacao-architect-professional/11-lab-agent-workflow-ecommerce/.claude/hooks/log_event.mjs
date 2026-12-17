#!/usr/bin/env node
/**
 * Acrescenta eventos de hook em data/audit/hooks.jsonl (best-effort). Porta de log_event.py.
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

process.exitCode = await main();
