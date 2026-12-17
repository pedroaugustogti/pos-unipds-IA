import assert from "node:assert/strict";
import { mkdtempSync, readFileSync, writeFileSync, mkdirSync } from "node:fs";
import { tmpdir } from "node:os";
import { join, resolve, dirname } from "node:path";
import { fileURLToPath } from "node:url";
import {
  checkApproval,
  evaluateRefundDecision,
  loadRefundPolicy,
  refundArgsHash,
  writeApproval,
  markApprovalConsumed,
  readApproval,
} from "../../src/domain/refund-policy.mjs";

const here = dirname(fileURLToPath(import.meta.url));
const REPO = resolve(here, "../../..");
const policy = loadRefundPolicy(REPO);
// Testes de limiar usam cópia com a flag desligada (modo de limiar original).
const thresholdPolicy = { ...policy, require_human_approval_all: false };
const args = { order_id: "ORD-2002", amount_cents: 25000, reason_id: "defect", currency: "BRL" };

// Limiar: até 10000 é automático.
{
  const r = evaluateRefundDecision({ policy: thresholdPolicy, args: { ...args, amount_cents: 10000 } });
  assert.equal(r.decision, "auto");
  assert.equal(r.canExecute, true);
}

// Acima do limiar sem aprovação: bloqueia.
{
  const r = evaluateRefundDecision({ policy: thresholdPolicy, args, approval: null });
  assert.equal(r.decision, "hitl");
  assert.equal(r.canExecute, false);
}

// Fracionamento: 6000 já reembolsados + 5000 = 11000 > limiar, então exige aprovação.
{
  const r = evaluateRefundDecision({ policy: thresholdPolicy, args: { ...args, amount_cents: 5000 }, refunded_before_cents: 6000 });
  assert.equal(r.decision, "hitl");
  assert.equal(r.exposure_cents, 11000);
}

// Aprovação ligada ao hash: mudar o valor invalida.
{
  const dir = mkdtempSync(join(tmpdir(), "refund-policy-"));
  mkdirSync(join(dir, "data/approvals"), { recursive: true });
  const { data } = writeApproval(dir, { ...args, approver: "teste" });
  assert.equal(checkApproval(data, args).ok, true);
  assert.equal(checkApproval(data, { ...args, amount_cents: 25001 }).ok, false);
  assert.equal(checkApproval(data, { ...args, reason_id: "cancel" }).ok, false);
}

// Expirada.
{
  const approval = { approved: true, expires_at: "2000-01-01T00:00:00Z", args_hash: refundArgsHash(args) };
  assert.equal(checkApproval(approval, args).ok, false);
}

// Uso único: depois de consumida, não vale.
{
  const dir = mkdtempSync(join(tmpdir(), "refund-policy-"));
  mkdirSync(join(dir, "data/approvals"), { recursive: true });
  writeApproval(dir, { ...args, approver: "teste" });
  assert.equal(markApprovalConsumed(dir, "ORD-2002", "uuid-1"), true);
  const after = readApproval(dir, "ORD-2002");
  assert.equal(after.refund_id, "uuid-1");
  assert.equal(checkApproval(after, args).ok, false);
}

// Arquivo inválido: bloqueia.
{
  assert.equal(checkApproval({ invalid: true }, args).ok, false);
}

// Flag require_human_approval_all desligada na política de runtime: volta o limiar.
assert.equal(policy.require_human_approval_all, false);

// Flag ligada (modo antigo), testada explicitamente: todo refund exige aprovação, mesmo abaixo do limiar.
{
  const flagPolicy = { ...policy, require_human_approval_all: true };
  const small = { ...args, amount_cents: 1000 };
  const blocked = evaluateRefundDecision({ policy: flagPolicy, args: small, approval: null });
  assert.equal(blocked.decision, "hitl");
  assert.equal(blocked.canExecute, false);

  const dir = mkdtempSync(join(tmpdir(), "refund-policy-"));
  mkdirSync(join(dir, "data/approvals"), { recursive: true });
  const { data } = writeApproval(dir, { ...small, approver: "teste" });
  const allowed = evaluateRefundDecision({ policy: flagPolicy, args: small, approval: data });
  assert.equal(allowed.decision, "hitl");
  assert.equal(allowed.canExecute, true);
}

// Paridade: a política YAML e o JSON de runtime concordam nos campos críticos.
{
  const yaml = readFileSync(resolve(REPO, "policy/hitl-refund.yaml"), "utf8");
  const yamlMax = Number(/auto_max_cents:\s*(\d+)/.exec(yaml)[1]);
  const yamlGated = /tool:\s*process_refund/.test(yaml);
  const yamlFlag = /require_human_approval_all:\s*(true|false)/.exec(yaml)?.[1] === "true";
  assert.equal(yamlMax, policy.auto_max_cents);
  assert.equal(yamlFlag, policy.require_human_approval_all === true, "flag YAML e JSON devem bater");
  assert.equal(yamlGated, true);
  assert.equal(policy.gated_tool, "process_refund");
}

console.log("refund-policy.test.mjs ok");

// reason_code estável para o evento policy_gate
{
  const auto = evaluateRefundDecision({ policy: { auto_max_cents: 10000 }, args: { ...args, amount_cents: 5000 } });
  assert.equal(auto.reason_code, "auto_within_limit");
  const missing = evaluateRefundDecision({ policy: { auto_max_cents: 10000 }, args: { ...args, amount_cents: 25000 }, approval: null });
  assert.equal(missing.reason_code, "approval_missing");
  assert.equal(missing.canExecute, false);
}
