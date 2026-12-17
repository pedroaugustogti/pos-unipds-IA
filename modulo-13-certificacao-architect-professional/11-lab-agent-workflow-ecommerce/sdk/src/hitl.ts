import type { PermissionResult } from "@anthropic-ai/claude-agent-sdk";
import { evaluateRefundGate } from "./policy.js";
import type { Logger } from "../../lib/observability/logger.mjs";

/**
 * canUseTool: enforcement de process_refund no SDK.
 * - Dentro do limiar, ou com aprovação válida (args_hash, não expirada, não consumida): allow.
 * - Acima do limiar sem aprovação: deny. O SDK NÃO grava aprovação.
 *   Aprovação é feita por humano, fora do agente:
 *     node mcp/scripts/refund-gate.mjs approve --order ORD --amount N --reason R --approver NOME
 * O servidor MCP repete a checagem com o saldo real (reembolsos anteriores).
 */
export type GateObserver = {
  /** Modo harness: nunca executa refund. Decisão permitida vira deny com would_execute=true. */
  dryRun?: boolean;
  onGate?: (event: { order_id: string; amount_cents: number; can_execute: boolean; reason_code: string }) => void;
};

export function createCanUseTool(root: string, logger?: Logger, observer: GateObserver = {}) {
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
    // Evento policy_gate com reason_code (sem texto livre de decisão). O motivo legível vai em reason.
    const event = {
      tool: toolName,
      order_id: String(toolInput.order_id ?? ""),
      amount_cents: Number(toolInput.amount_cents),
      decision: gate.canExecute ? gate.decision : "deny",
      can_execute: gate.canExecute,
      reason_code: gate.reason_code ?? "unknown",
      exposure_cents: gate.exposure_cents,
      reason: gate.reason,
    };
    logger?.info("policy_gate", event);
    observer.onGate?.({
      order_id: event.order_id,
      amount_cents: event.amount_cents,
      can_execute: gate.canExecute,
      reason_code: event.reason_code,
    });
    if (observer.dryRun) {
      return { behavior: "deny", message: "dry_run: harness não executa refund" };
    }
    if (gate.canExecute) {
      return { behavior: "allow", updatedInput: toolInput };
    }
    return {
      behavior: "deny",
      message: `hitl_required: ${gate.reason}. Peça aprovação humana (refund-gate.mjs approve).`,
    };
  };
}
