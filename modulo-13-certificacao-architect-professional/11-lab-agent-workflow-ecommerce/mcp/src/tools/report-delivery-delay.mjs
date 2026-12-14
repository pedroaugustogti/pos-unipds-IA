import { z } from "zod";
import { reportDeliveryDelay } from "../domain/support-cases.mjs";
import { ok, fail } from "../lib/mcp-response.mjs";
import { deliveryKey } from "./keys.mjs";

/**
 * @param {import('@modelcontextprotocol/sdk/server/mcp.js').McpServer} server
 * @param {{ audit: (e: object) => void, deliverySlaDays: number }} deps
 */
export function registerReportDeliveryDelay(server, { audit, deliverySlaDays }) {
  server.registerTool(
    "report_delivery_delay",
    {
      description:
        "Abre/consulta caso de atraso. Exige claimant_email = From do inbound. Idempotente. Não reembolsa.",
      inputSchema: {
        order_id: z.string().describe("order_number / uuid / id"),
        claimant_email: z
          .string()
          .email()
          .describe("From do e-mail inbound (brief.ids.fromEmail)"),
        claimed_delay_days: z
          .number()
          .int()
          .nonnegative()
          .optional()
          .describe("Dias de atraso relatados pelo cliente"),
        customer_note: z
          .string()
          .optional()
          .describe("Trecho livre da reclamação"),
        idempotency_key: z.string().optional(),
      },
    },
    async (args) => {
      try {
        const key = args.idempotency_key || deliveryKey(args);
        const result = await reportDeliveryDelay({
          ...args,
          idempotency_key: key,
          deliverySlaDays,
        });
        if (result?.error) return fail(result.error);
        audit({
          tool: "report_delivery_delay",
          replayed: result.replayed,
          key,
          order_id: result.order_id,
          assessment: result.assessment,
          ownership: "ok",
        });
        return ok(result);
      } catch (e) {
        return fail(String(e?.message || e));
      }
    },
  );
}
