import { z } from "zod";
import { processRefund } from "../domain/orders.mjs";
import { ok, fail } from "../lib/mcp-response.mjs";
import { refundKey } from "./keys.mjs";

/**
 * @param {import('@modelcontextprotocol/sdk/server/mcp.js').McpServer} server
 * @param {{ audit: (e: object) => void }} deps
 */
export function registerProcessRefund(server, { audit }) {
  server.registerTool(
    "process_refund",
    {
      description:
        "Reembolso idempotente no EverShop. Exige claimant_email = From do inbound. Host aplica HITL se amount_cents > limiar.",
      inputSchema: {
        order_id: z.string().describe("order_number / uuid / id"),
        claimant_email: z
          .string()
          .email()
          .describe("From do e-mail inbound (brief.ids.fromEmail)"),
        amount_cents: z.number().int().positive(),
        currency: z.enum(["BRL", "USD"]),
        reason_id: z.string().describe("Ex.: wrong_size | defect | cancel"),
        idempotency_key: z
          .string()
          .optional()
          .describe("Se omitido, gerado de order+reason+amount"),
      },
    },
    async (args) => {
      try {
        const key = args.idempotency_key || refundKey(args);
        const result = await processRefund({ ...args, idempotency_key: key });
        if (result?.error) return fail(result.error);
        audit({
          tool: "process_refund",
          replayed: result.replayed,
          key,
          refund_id: result.refund_id,
          order_id: result.order_id,
          ownership: "ok",
        });
        return ok(result);
      } catch (e) {
        return fail(String(e?.message || e));
      }
    },
  );
}
