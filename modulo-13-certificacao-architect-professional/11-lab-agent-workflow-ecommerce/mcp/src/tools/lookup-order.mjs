import { z } from "zod";
import { findOrder } from "../domain/orders.mjs";
import { assertOrderClaimant } from "../lib/order-ownership.mjs";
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
        "Busca pedido EverShop. Exige claimant_email = From do inbound; ownership_mismatch se não for o titular.",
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
        const order = await findOrder(order_id);
        if (!order) return fail(`Pedido ${order_id} não encontrado`);
        const ownership = assertOrderClaimant(order, claimant_email);
        if (!ownership.ok) {
          audit({
            tool: "lookup_order",
            order_id: order.order_number,
            ownership: ownership.code,
          });
          return fail(ownership.error);
        }
        audit({
          tool: "lookup_order",
          order_id: order.order_number,
          order_uuid: order.uuid,
          ownership: "ok",
        });
        return ok(order);
      } catch (e) {
        return fail(String(e?.message || e));
      }
    },
  );
}
