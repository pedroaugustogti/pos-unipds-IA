import { z } from "zod";
import { findCustomer } from "../domain/orders.mjs";
import { normalizeEmail } from "../lib/order-ownership.mjs";
import { maskEmail } from "../lib/pii.mjs";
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
        "Dados de cadastro do próprio solicitante (From), mascarados. Somente leitura.",
      inputSchema: {
        claimant_email: z
          .string()
          .email()
          .describe("E-mail de quem escreveu (From do e-mail recebido). Obrigatório."),
        customer_id: z
          .string()
          .optional()
          .describe("Opcional: ID numérico ou UUID do cliente, se já conhecido"),
      },
    },
    async ({ claimant_email, customer_id }) => {
      try {
        const claim = normalizeEmail(claimant_email);
        const customer = await findCustomer({ customer_id, email: claim });
        if (!customer) return fail("Cliente não encontrado para este e-mail");
        // Gate de ownership: o registro só sai se o e-mail do cadastro for o do solicitante.
        if (normalizeEmail(customer.email) !== claim) {
          audit({ tool: "lookup_customer", ownership: "ownership_mismatch" });
          return fail("ownership_mismatch: o e-mail do solicitante não corresponde ao cadastro");
        }
        audit({ tool: "lookup_customer", customer_id: customer.id, ownership: "ok" });
        return ok({
          customer_id: customer.id,
          status: customer.status,
          group_id: customer.group_id,
          email: maskEmail(customer.email),
          created_at: customer.created_at,
        });
      } catch (e) {
        return fail(String(e?.message || e));
      }
    },
  );
}
