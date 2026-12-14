import { z } from "zod";
import { findCustomer } from "../domain/orders.mjs";
import { ok, fail } from "../lib/mcp-response.mjs";

/**
 * @param {import('@modelcontextprotocol/sdk/server/mcp.js').McpServer} server
 * @param {{ audit: (e: object) => void }} deps
 */
export function registerLookupCustomer(server, { audit }) {
  server.registerTool(
    "lookup_customer",
    {
      description:
        "Busca cliente EverShop por customer_id (id numérico/uuid) ou e-mail. Somente leitura.",
      inputSchema: {
        customer_id: z
          .string()
          .optional()
          .describe("ID numérico ou UUID do customer EverShop"),
        email: z.string().email().optional().describe("E-mail cadastrado"),
      },
    },
    async ({ customer_id, email }) => {
      try {
        const customer = await findCustomer({ customer_id, email });
        if (!customer) return fail("Cliente não encontrado");
        audit({ tool: "lookup_customer", customer_id: customer.id });
        return ok(customer);
      } catch (e) {
        return fail(String(e?.message || e));
      }
    },
  );
}
