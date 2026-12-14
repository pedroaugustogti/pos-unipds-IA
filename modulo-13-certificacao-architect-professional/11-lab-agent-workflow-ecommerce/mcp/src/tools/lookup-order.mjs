import { z } from "zod";
import { findOrder } from "../domain/orders.mjs";
import { ok, fail } from "../lib/mcp-response.mjs";

/**
 * @param {import('@modelcontextprotocol/sdk/server/mcp.js').McpServer} server
 * @param {{ audit: (e: object) => void }} deps
 */
export function registerLookupOrder(server, { audit }) {
  server.registerTool(
    "lookup_order",
    {
      description:
        "Busca pedido EverShop por order_number (ex.: 10001), uuid ou order_id. Retorna status, totais, itens e pagamentos.",
      inputSchema: {
        order_id: z
          .string()
          .describe("order_number, ORD-10001, uuid ou id numérico"),
      },
    },
    async ({ order_id }) => {
      try {
        const order = await findOrder(order_id);
        if (!order) return fail(`Pedido ${order_id} não encontrado`);
        audit({
          tool: "lookup_order",
          order_id: order.order_number,
          order_uuid: order.uuid,
        });
        return ok(order);
      } catch (e) {
        return fail(String(e?.message || e));
      }
    },
  );
}
