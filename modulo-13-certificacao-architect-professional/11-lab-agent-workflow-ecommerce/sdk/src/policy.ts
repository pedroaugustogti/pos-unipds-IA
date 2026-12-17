import { spawnSync } from "node:child_process";
import { resolve } from "node:path";

/**
 * Decisão de HITL delegada à CLI única (mcp/scripts/refund-gate.mjs).
 * Não há lógica duplicada aqui: o SDK, o hook e o servidor MCP usam a mesma regra.
 */
export type GateResult = {
  decision: "auto" | "hitl";
  canExecute: boolean;
  exposure_cents: number;
  reason: string;
  reason_code?: string;
};

export function evaluateRefundGate(
  root: string,
  orderId: string,
  amountCents: number,
  reasonId: string,
  currency = "BRL",
): GateResult {
  const proc = spawnSync(
    "node",
    [resolve(root, "mcp/scripts/refund-gate.mjs"), "gate"],
    {
      input: JSON.stringify({
        order_id: orderId,
        amount_cents: amountCents,
        reason_id: reasonId,
        currency,
      }),
      encoding: "utf8",
      cwd: root,
      timeout: 20_000,
    },
  );
  // Falha fechada: sem saída válida, o gate bloqueia.
  try {
    const parsed = JSON.parse(proc.stdout || "{}") as GateResult;
    if (proc.error) throw proc.error;
    return parsed;
  } catch {
    return {
      decision: "hitl",
      canExecute: false,
      exposure_cents: amountCents,
      reason: `gate indisponível: ${(proc.stderr || proc.error?.message || "").trim()}`,
      reason_code: "gate_unavailable",
    };
  }
}
