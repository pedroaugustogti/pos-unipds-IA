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
        "Verifica pagamento do pedido EverShop (payment_status + payment_transaction). Status lab: captured/pending/failed/refunded.",
      inputSchema: {
        order_id: z
          .string()
          .describe("order_number, ORD-10001, uuid ou id numérico"),
      },
    },
    async ({ order_id }) => {
      try {
        const payment = await verifyPayment(order_id);
        if (!payment) return fail(`Pagamento para ${order_id} não encontrado`);
        audit({
          tool: "verify_payment",
          order_id: payment.order_id,
          payment_id: payment.id,
          status: payment.status,
        });
        return ok(payment);
      } catch (e) {
        return fail(String(e?.message || e));
      }
    },
  );
}
