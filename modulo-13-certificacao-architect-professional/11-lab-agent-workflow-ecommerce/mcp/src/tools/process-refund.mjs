import { z } from "zod";
import { appendFileSync, mkdirSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { processRefund } from "../domain/orders.mjs";
import { refundArgsHash } from "../domain/refund-policy.mjs";
import { ok, fail } from "../lib/mcp-response.mjs";
import { refundKey } from "./keys.mjs";

const REPO_ROOT = resolve(dirname(fileURLToPath(import.meta.url)), "../../..");
const REFUND_AUDIT = resolve(REPO_ROOT, "data/audit/refunds.jsonl");

/**
 * @param {import('@modelcontextprotocol/sdk/server/mcp.js').McpServer} server
 * @param {{ audit: (e: object) => void }} deps
 */
export function registerProcessRefund(server, { audit }) {
  server.registerTool(
    "process_refund",
    {
      description:
        "Reembolsa o pedido (idempotente). Só após verify_payment confirmar pagamento capturado. Acima de R$ 100 no total do pedido, exige aprovação humana (hitl_required).",
      inputSchema: {
        order_id: z.string().describe("Número do pedido (ex.: ORD-2002), uuid ou id numérico, vindo de lookup_order"),
        claimant_email: z
          .string()
          .email()
          .describe("E-mail de quem pediu o reembolso, o mesmo From do e-mail recebido. Obrigatório."),
        amount_cents: z
          .number()
          .int()
          .positive()
          .describe("Valor a reembolsar em centavos. Não pode passar do saldo reembolsável do pedido."),
        currency: z.enum(["BRL", "USD"]).describe("Moeda do pedido"),
        reason_id: z.string().describe("Motivo: wrong_size | defect | cancel"),
        idempotency_key: z
          .string()
          .optional()
          .describe("Opcional. Se omitido, é gerado a partir de order_id, reason_id e amount_cents"),
      },
    },
    async (args) => {
      try {
        const key = args.idempotency_key || refundKey(args);
        const result = await processRefund({ ...args, idempotency_key: key });
        if (result?.error) {
          audit({ tool: "process_refund", code: result.code || "error", order_id: args.order_id });
          return fail(result.error);
        }
        audit({
          tool: "process_refund",
          replayed: result.replayed,
          key,
          refund_id: result.refund_id,
          order_id: result.order_id,
          decision: result.decision ?? "replay",
          ownership: "ok",
        });
        if (!result.replayed) {
          // Trilha de auditoria local: uma linha por refund executado. Sem PII.
          mkdirSync(dirname(REFUND_AUDIT), { recursive: true });
          appendFileSync(
            REFUND_AUDIT,
            JSON.stringify({
              ts: new Date().toISOString(),
              refund_id: result.refund_id,
              order_id: result.order_id,
              amount_cents: result.amount_cents,
              currency: result.currency,
              reason_id: result.reason_id,
              decision: result.decision,
              exposure_cents: result.exposure_cents,
              args_hash: refundArgsHash({
                order_id: result.order_id,
                amount_cents: result.amount_cents,
                reason_id: result.reason_id,
                currency: result.currency,
              }),
            }) + "\n",
          );
        }
        return ok(result);
      } catch (e) {
        return fail(String(e?.message || e));
      }
    },
  );
}
