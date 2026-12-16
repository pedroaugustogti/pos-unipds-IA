import { z } from "zod";
import { verifyPayment } from "../domain/orders.mjs";
import { ok, fail } from "../lib/mcp-response.mjs";

/**
 * @param {import('@modelcontextprotocol/sdk/server/mcp.js').McpServer} server
 * @param {{ audit: (e: object) => void }} deps
 */
export function registerVerifyPayment(server, { audit }) {
  server.registerTool(
    "verify_payment",
    {
      description:
        "Status do pagamento (capturado, reembolsado, falhou). Exige claimant_email (From). Somente leitura.",
      inputSchema: {
        order_id: z
          .string()
          .describe("order_number, ORD-10001, uuid ou id numérico"),
        claimant_email: z
          .string()
          .email()
          .describe("From do e-mail inbound (brief.ids.fromEmail)"),
      },
    },
    async ({ order_id, claimant_email }) => {
      try {
        const payment = await verifyPayment(order_id, { claimant_email });
        if (!payment) return fail(`Pagamento para ${order_id} não encontrado`);
        if (payment.error) return fail(payment.error);
        audit({
          tool: "verify_payment",
          order_id: payment.order_id,
          payment_id: payment.id,
          status: payment.status,
          ownership: "ok",
        });
        return ok(payment);
      } catch (e) {
        return fail(String(e?.message || e));
      }
    },
  );
}
