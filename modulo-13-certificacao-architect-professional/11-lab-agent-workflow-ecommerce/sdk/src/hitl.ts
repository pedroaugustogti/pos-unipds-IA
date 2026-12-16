import type { PermissionResult } from "@anthropic-ai/claude-agent-sdk";
import { evaluateRefundGate } from "./policy.js";

/**
 * canUseTool: enforcement de process_refund no SDK.
 * - Dentro do limiar, ou com aprovação válida (args_hash, não expirada, não consumida): allow.
 * - Acima do limiar sem aprovação: deny. O SDK NÃO grava aprovação.
 *   Aprovação é feita por humano, fora do agente:
 *     node mcp/scripts/refund-gate.mjs approve --order ORD --amount N --reason R --approver NOME
 * O servidor MCP repete a checagem com o saldo real (reembolsos anteriores).
 */
export function createCanUseTool(root: string) {
  return async (toolName: string, toolInput: Record<string, unknown>): Promise<PermissionResult> => {
    const isRefund =
      toolName === "mcp__ecommerce__process_refund" || toolName.endsWith("__process_refund");
    if (!isRefund) {
      return { behavior: "allow", updatedInput: toolInput };
    }

    const gate = evaluateRefundGate(
      root,
      String(toolInput.order_id ?? ""),
      Number(toolInput.amount_cents),
      String(toolInput.reason_id ?? ""),
      String(toolInput.currency ?? "BRL"),
    );
    if (gate.canExecute) {
      console.error(`[HITL] allow process_refund (${gate.decision}): ${gate.reason}`);
      return { behavior: "allow", updatedInput: toolInput };
    }
    console.error(`[HITL] deny process_refund: ${gate.reason}`);
    return {
      behavior: "deny",
      message: `hitl_required: ${gate.reason}. Peça aprovação humana (refund-gate.mjs approve).`,
    };
  };
}
