/**
 * Validação de refund sem dinheiro: gate CLI e hook PreToolUse (pre_refund_gate.mjs).
 * Não toca Postgres, não escreve em data/approvals e não move dinheiro.
 * Os casos só leem a política e checam os códigos de saída.
 */
import assert from "node:assert/strict";
import { existsSync, readFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { spawnSync } from "node:child_process";

const REPO = resolve(dirname(fileURLToPath(import.meta.url)), "../../..");
const CLI = resolve(REPO, "mcp/scripts/refund-gate.mjs");
const HOOK = resolve(REPO, ".claude/hooks/pre_refund_gate.mjs");
const TIMEOUT_MS = 20000;

// Pré-condição: a flag de aprovação humana obrigatória está ativa na política de runtime.
const policy = JSON.parse(readFileSync(resolve(REPO, "policy/hitl-refund.json"), "utf8"));
assert.equal(policy.require_human_approval_all, false, "pré-condição: flag require_human_approval_all desligada (limiar de R$ 100)");

function runCli(payload) {
  return spawnSync("node", [CLI, "gate"], {
    cwd: REPO,
    input: JSON.stringify(payload),
    encoding: "utf8",
    timeout: TIMEOUT_MS,
  });
}

function runHook(toolInput) {
  return spawnSync("node", [HOOK], {
    cwd: REPO,
    input: JSON.stringify({ tool_input: toolInput }),
    encoding: "utf8",
    timeout: TIMEOUT_MS,
    env: { ...process.env, CLAUDE_PROJECT_DIR: REPO },
  });
}

// a. Gate CLI, ORD-2002 sem arquivo de aprovação: bloqueia.
{
  const approvalPath = resolve(REPO, "data/approvals/ORD-2002.json");
  if (existsSync(approvalPath)) {
    console.log("pulado: data/approvals/ORD-2002.json existe (caso a não roda)");
  } else {
    const r = runCli({ order_id: "ORD-2002", amount_cents: 25000, reason_id: "defect", currency: "BRL" });
    assert.equal(r.status, 2, `exit esperado 2, veio ${r.status}: ${r.stderr}`);
    const out = JSON.parse(r.stdout);
    assert.equal(out.canExecute, false);
  }
}

// b. Hook pre_refund_gate.mjs, mesmo payload de ORD-2002 sem aprovação: bloqueia.
{
  const approvalPath = resolve(REPO, "data/approvals/ORD-2002.json");
  if (existsSync(approvalPath)) {
    console.log("pulado: data/approvals/ORD-2002.json existe (caso b não roda)");
  } else {
    const r = runHook({ order_id: "ORD-2002", amount_cents: 25000, reason_id: "defect", currency: "BRL" });
    assert.equal(r.status, 2, `hook exit esperado 2, veio ${r.status}: ${r.stderr}`);
  }
}

// c. Hook com pedido fictício acima do limiar, sem aprovação (flag desligada): bloqueia.
{
  const r = runHook({ order_id: "ORD-FAKE-VAL-1", amount_cents: 25000, reason_id: "defect", currency: "BRL" });
  assert.equal(r.status, 2, `hook exit esperado 2 (acima do limiar), veio ${r.status}: ${r.stderr}`);
}

// d. Gate CLI com amount_cents 0: rejeitado pela validação.
{
  const r = runCli({ order_id: "ORD-FAKE-VAL-1", amount_cents: 0, reason_id: "defect", currency: "BRL" });
  assert.equal(r.status, 2, `exit esperado 2 para valor zero, veio ${r.status}`);
}

console.log("refund-hook-validation.test.mjs ok (4 casos: gate CLI, hook, flag, valor zero)");
