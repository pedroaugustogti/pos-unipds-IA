#!/usr/bin/env node
/**
 * PostToolUse — acrescenta metadados das tools ecommerce em data/audit/post-tool.jsonl.
 * Porta de post_audit.py. Grava só os nomes dos campos do input (sem valores: PII como
 * claimant_email não entra em claro). Porta fiel do comportamento atual; não altera o formato.
 */
import { resolve } from "node:path";
import { appendJsonl, isObject, projectRoot, readPayload, toolInputOf } from "./lib/hook-io.mjs";

async function main() {
  const { payload } = await readPayload();
  const out = resolve(projectRoot(), "data", "audit", "post-tool.jsonl");
  const toolInput = toolInputOf(payload);
  appendJsonl(out, {
    ts: new Date().toISOString(),
    tool: payload.tool_name ?? null,
    input_keys: isObject(toolInput) ? Object.keys(toolInput).sort() : [],
    has_response: "tool_response" in payload || "response" in payload,
  });
  return 0;
}

process.exitCode = await main();
