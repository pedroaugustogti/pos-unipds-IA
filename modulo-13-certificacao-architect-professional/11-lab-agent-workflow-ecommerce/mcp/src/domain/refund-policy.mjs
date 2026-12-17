/**
 * Decisão única de HITL para refund (fonte de verdade).
 * Usada pelo servidor MCP (processRefund), pelo hook PreToolUse (via mcp/scripts/refund-gate.mjs)
 * e pelo runner do SDK. Sem I/O de banco; I/O de arquivo só em approvals.
 *
 * Regra: a exposição do pedido (já reembolsado + este amount_cents) é comparada ao
 * auto_max_cents. Acima do limiar exige aprovação ligada aos args (args_hash), não
 * expirada e ainda não consumida.
 */
import { createHash } from "node:crypto";
import { existsSync, readFileSync, writeFileSync, mkdirSync } from "node:fs";
import { resolve, dirname } from "node:path";

/**
 * @param {{ order_id: string, amount_cents: number, reason_id: string, currency?: string }} args
 */
export function refundArgsHash({ order_id, amount_cents, reason_id, currency }) {
  const canon = JSON.stringify([
    String(order_id),
    Number(amount_cents),
    String(reason_id),
    String(currency || "BRL").toUpperCase(),
  ]);
  return createHash("sha256").update(canon).digest("hex");
}

/** @param {string} root */
export function loadRefundPolicy(root) {
  return JSON.parse(readFileSync(resolve(root, "policy/hitl-refund.json"), "utf8"));
}

/** @param {string} root @param {string} orderId */
export function approvalPath(root, orderId) {
  return resolve(root, "data/approvals", `${orderId}.json`);
}

/** @returns {object|null} */
export function readApproval(root, orderId) {
  const p = approvalPath(root, orderId);
  if (!existsSync(p)) return null;
  try {
    return JSON.parse(readFileSync(p, "utf8"));
  } catch {
    return { invalid: true };
  }
}

/**
 * @param {object|null} approval
 * @param {{ order_id: string, amount_cents: number, reason_id: string, currency?: string }} args
 * @param {Date} [now]
 */
export function checkApproval(approval, args, now = new Date()) {
  if (!approval) return { ok: false, code: "approval_missing", reason: "missing approval file" };
  if (approval.invalid) return { ok: false, code: "approval_invalid", reason: "approval file is not valid JSON" };
  if (approval.approved !== true) return { ok: false, code: "approval_not_approved", reason: "approval.approved is not true" };
  if (approval.consumed_at) return { ok: false, code: "approval_consumed", reason: "approval already consumed" };
  if (!approval.expires_at || new Date(approval.expires_at) <= now) {
    return { ok: false, code: "approval_expired", reason: "approval expired or without expires_at" };
  }
  if (approval.args_hash !== refundArgsHash(args)) {
    return { ok: false, code: "approval_mismatch", reason: "approval args_hash mismatch (bind_approval_to)" };
  }
  return { ok: true, code: "approval_valid", reason: "approval bound to args" };
}

/**
 * @param {{
 *   policy: { auto_max_cents: number, require_human_approval_all?: boolean },
 *   args: { order_id: string, amount_cents: number, reason_id: string, currency?: string },
 *   refunded_before_cents?: number,
 *   approval?: object|null,
 *   now?: Date,
 * }} input
 * @returns {{ decision: 'auto'|'hitl', canExecute: boolean, exposure_cents: number, reason: string, reason_code: string }}
 */
export function evaluateRefundDecision({
  policy,
  args,
  refunded_before_cents = 0,
  approval = null,
  now = new Date(),
}) {
  const exposure = Number(refunded_before_cents) + Number(args.amount_cents);
  if (policy.require_human_approval_all === true) {
    const check = checkApproval(approval, args, now);
    return {
      decision: "hitl",
      canExecute: check.ok,
      exposure_cents: exposure,
      reason: `require_human_approval_all: ${check.reason}`,
      reason_code: check.code,
    };
  }
  const auto = Number(policy.auto_max_cents);
  if (exposure <= auto) {
    return {
      decision: "auto",
      canExecute: true,
      exposure_cents: exposure,
      reason: `exposure ${exposure} <= auto_max_cents ${auto}`,
      reason_code: "auto_within_limit",
    };
  }
  const check = checkApproval(approval, args, now);
  return {
    decision: "hitl",
    canExecute: check.ok,
    exposure_cents: exposure,
    reason: `exposure ${exposure} > auto_max_cents ${auto}: ${check.reason}`,
    reason_code: check.code,
  };
}

/**
 * Grava aprovação. Chamada só pelo script de aprovação humana (mcp/scripts/refund-gate.mjs approve).
 * @param {string} root
 * @param {{ order_id: string, amount_cents: number, reason_id: string, currency?: string, approver: string, ttl_hours?: number }} input
 */
export function writeApproval(root, input) {
  const ttl = Number(input.ttl_hours ?? 24);
  const now = new Date();
  const data = {
    approved: true,
    order_id: String(input.order_id),
    amount_cents: Number(input.amount_cents),
    reason_id: String(input.reason_id),
    currency: String(input.currency || "BRL").toUpperCase(),
    args_hash: refundArgsHash(input),
    approver_role: "finance_ops",
    approved_by: String(input.approver),
    approved_at: now.toISOString(),
    expires_at: new Date(now.getTime() + ttl * 3600_000).toISOString(),
    consumed_at: null,
    refund_id: null,
  };
  const p = approvalPath(root, input.order_id);
  mkdirSync(dirname(p), { recursive: true });
  writeFileSync(p, JSON.stringify(data, null, 2) + "\n", "utf8");
  return { path: p, data };
}

/**
 * Marca aprovação como consumida após refund confirmado (uso único).
 * @param {string} root @param {string} orderId @param {string} refundId
 */
export function markApprovalConsumed(root, orderId, refundId) {
  const p = approvalPath(root, orderId);
  const data = readApproval(root, orderId);
  if (!data || data.invalid) return false;
  data.consumed_at = new Date().toISOString();
  data.refund_id = refundId;
  writeFileSync(p, JSON.stringify(data, null, 2) + "\n", "utf8");
  return true;
}
