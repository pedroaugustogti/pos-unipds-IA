import type { HookInput, HookJSONOutput } from "@anthropic-ai/claude-agent-sdk";
import { appendFileSync, mkdirSync } from "node:fs";
import { resolve } from "node:path";
import { evaluateRefundGate } from "./policy.js";

/**
 * Hooks do SDK:
 * - PreToolUse em process_refund: só audita (HITL de bloqueio fica em canUseTool,
 *   que grava approval antes de allow — evita corrida deny×approve).
 * - No Claude Code CLI, o enforcement determinístico é `.claude/hooks/pre_refund_gate.py`.
 */
export function createSdkHooks(root: string) {
  const auditPath = resolve(root, "data/audit/sdk-hooks.jsonl");
  mkdirSync(resolve(root, "data/audit"), { recursive: true });

  const audit = (row: Record<string, unknown>) => {
    appendFileSync(auditPath, JSON.stringify({ ...row, ts: new Date().toISOString() }) + "\n");
  };

  const preRefund = async (input: HookInput): Promise<HookJSONOutput> => {
    if (input.hook_event_name !== "PreToolUse") return {};
    if (!String(input.tool_name).includes("process_refund")) return {};

    const toolInput = input.tool_input as {
      order_id?: string;
      amount_cents?: number;
      reason_id?: string;
    };
    const gate = evaluateRefundGate(
      root,
      String(toolInput.order_id ?? ""),
      Number(toolInput.amount_cents),
      String(toolInput.reason_id ?? ""),
    );
    audit({ event: "PreToolUse", tool: input.tool_name, gate });
    return {};
  };

  const postAudit = async (input: HookInput): Promise<HookJSONOutput> => {
    if (input.hook_event_name !== "PostToolUse") return {};
    audit({ event: "PostToolUse", tool: input.tool_name });
    return {};
  };

  return {
    PreToolUse: [{ matcher: "mcp__ecommerce__process_refund", hooks: [preRefund] }],
    PostToolUse: [{ matcher: "mcp__ecommerce__.*", hooks: [postAudit] }],
  };
}
