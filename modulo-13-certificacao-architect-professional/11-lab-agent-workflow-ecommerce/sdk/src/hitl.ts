import * as readline from "node:readline/promises";
import { stdin as input, stdout as output } from "node:process";
import { writeFileSync, mkdirSync } from "node:fs";
import { dirname } from "node:path";
import type { PermissionResult } from "@anthropic-ai/claude-agent-sdk";
import { evaluateRefundGate } from "./policy.js";

export async function promptLine(question: string): Promise<string> {
  const rl = readline.createInterface({ input, output });
  try {
    return (await rl.question(question)).trim();
  } finally {
    rl.close();
  }
}

/** canUseTool: gate determinístico + prompt HITL para process_refund. */
export function createCanUseTool(root: string) {
  return async (toolName: string, toolInput: Record<string, unknown>): Promise<PermissionResult> => {
    const isRefund =
      toolName === "mcp__ecommerce__process_refund" ||
      toolName.endsWith("__process_refund");

    if (!isRefund) {
      return { behavior: "allow", updatedInput: toolInput };
    }

    const orderId = String(toolInput.order_id ?? "");
    const amountCents = Number(toolInput.amount_cents);
    const reasonId = String(toolInput.reason_id ?? "");
    const gate = evaluateRefundGate(root, orderId, amountCents, reasonId);

    if (gate.canExecute) {
      console.error(`[HITL] allow process_refund (${gate.decision}): ${gate.reason}`);
      return { behavior: "allow", updatedInput: toolInput };
    }

    console.error(`[HITL] blocked initially: ${gate.reason}`);
    console.error(`Approval file expected at: ${gate.approvalPath}`);
    const answer = await promptLine(
      `Approve refund ${orderId} / ${amountCents} cents / ${reasonId}? [approve/deny]: `,
    );

    if (answer.toLowerCase() !== "approve") {
      return { behavior: "deny", message: "Human denied refund in HITL prompt." };
    }

    mkdirSync(dirname(gate.approvalPath), { recursive: true });
    writeFileSync(
      gate.approvalPath,
      JSON.stringify(
        {
          approved: true,
          order_id: orderId,
          amount_cents: amountCents,
          reason_id: reasonId,
          approver_role: "finance_ops",
          approved_by: "sdk-hitl",
          note: "approved via Agent SDK canUseTool",
        },
        null,
        2,
      ) + "\n",
      "utf8",
    );

    return { behavior: "allow", updatedInput: toolInput };
  };
}
