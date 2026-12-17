#!/usr/bin/env node
/**
 * PreToolUse gate para mcp__ecommerce__process_refund (Claude Code CLI).
 *
 * Não duplica a regra: chama a mesma decisão do servidor MCP (mcp/scripts/refund-gate.mjs),
 * que é também a função usada por sdk/src/policy.ts (evaluateRefundGate).
 * Falha fechada: se o gate não rodar, expirar ou não responder, o refund é bloqueado (exit 2).
 * O hook não lê o banco, então refunded_before_cents = 0 (limite inferior). O servidor MCP
 * recalcula o saldo real e é a barreira final.
 *
 * Porta de pre_refund_gate.py.
 */
import { spawnSync } from "node:child_process";
import { resolve } from "node:path";
import { block, projectRoot, readPayload, toolInputOf } from "./lib/hook-io.mjs";

const GATE_TIMEOUT_MS = 20_000;

async function main() {
  const { ok, payload } = await readPayload();
  if (!ok) return block("refund blocked: hook recebeu payload inválido");

  const root = projectRoot();
  const inp = toolInputOf(payload);
  const gateInput = {
    order_id: String(inp.order_id ?? ""),
    amount_cents: inp.amount_cents ?? null,
    reason_id: String(inp.reason_id ?? ""),
    currency: String(inp.currency ?? "BRL"),
  };

  const proc = spawnSync("node", [resolve(root, "mcp", "scripts", "refund-gate.mjs"), "gate"], {
    input: JSON.stringify(gateInput),
    encoding: "utf8",
    timeout: GATE_TIMEOUT_MS,
    cwd: root,
  });

  if (proc.error) {
    return block(`refund blocked: gate indisponível (${proc.error.message})`);
  }
  if (proc.status !== 0) {
    const detail = (proc.stdout || proc.stderr || "").trim();
    return block(`HITL required: ${detail}. Aprovação: node mcp/scripts/refund-gate.mjs approve ...`);
  }
  return 0;
}

process.exitCode = await main();
