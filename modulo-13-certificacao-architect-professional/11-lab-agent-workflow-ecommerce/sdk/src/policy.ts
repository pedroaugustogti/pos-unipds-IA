import { readFileSync, existsSync } from "node:fs";
import { resolve } from "node:path";

export type Policy = {
  auto_max_cents: number;
  gated_tool: string;
  approval_file_pattern: string;
};

export type GateResult = {
  decision: "auto" | "hitl";
  canExecute: boolean;
  approvalPath: string;
  reason: string;
};

export function loadPolicy(root: string): Policy {
  return JSON.parse(readFileSync(resolve(root, "policy/hitl-refund.json"), "utf8"));
}

export function evaluateRefundGate(
  root: string,
  orderId: string,
  amountCents: number,
  reasonId: string,
): GateResult {
  const policy = loadPolicy(root);
  const approvalPath = resolve(root, "data/approvals", `${orderId}.json`);
  if (amountCents <= policy.auto_max_cents) {
    return {
      decision: "auto",
      canExecute: true,
      approvalPath,
      reason: `amount_cents ${amountCents} <= auto_max_cents ${policy.auto_max_cents}`,
    };
  }
  if (!existsSync(approvalPath)) {
    return {
      decision: "hitl",
      canExecute: false,
      approvalPath,
      reason: "missing approval file",
    };
  }
  const data = JSON.parse(readFileSync(approvalPath, "utf8"));
  const bound =
    data.approved === true &&
    Number(data.amount_cents) === amountCents &&
    String(data.reason_id) === reasonId;
  return {
    decision: "hitl",
    canExecute: bound,
    approvalPath,
    reason: bound ? "approval bound to args" : "approval missing or args mismatch",
  };
}
