import { z } from "zod";
import { reportProductIssue } from "../domain/support-cases.mjs";
import { ok, fail } from "../lib/mcp-response.mjs";
import { productIssueKey } from "./keys.mjs";

/**
 * @param {import('@modelcontextprotocol/sdk/server/mcp.js').McpServer} server
 * @param {{ audit: (e: object) => void }} deps
 */
export function registerReportProductIssue(server, { audit }) {
  server.registerTool(
    "report_product_issue",
    {
      description:
        "Abre/consulta caso de produto errado/defeito/danificado/faltante. Exige claimant_email = From do inbound. Idempotente.",
      inputSchema: {
        order_id: z.string().describe("order_number / uuid / id"),
        claimant_email: z
          .string()
          .email()
          .describe("From do e-mail inbound (brief.ids.fromEmail)"),
        issue_type: z
          .enum(["wrong_item", "defect", "damaged", "missing_item"])
          .describe("Tipo do problema"),
        sku: z
          .string()
          .optional()
          .describe("SKU do item (deve existir no pedido)"),
        qty: z.number().int().positive().optional(),
        description: z.string().optional().describe("Descrição do problema"),
        preferred_resolution: z
          .enum(["replacement", "refund", "store_credit"])
          .optional(),
        idempotency_key: z.string().optional(),
      },
    },
    async (args) => {
      try {
        const key = args.idempotency_key || productIssueKey(args);
        const result = await reportProductIssue({
          ...args,
          idempotency_key: key,
        });
        if (result?.error) return fail(result.error);
        audit({
          tool: "report_product_issue",
          replayed: result.replayed,
          key,
          order_id: result.order_id,
          issue_type: result.issue_type,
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
