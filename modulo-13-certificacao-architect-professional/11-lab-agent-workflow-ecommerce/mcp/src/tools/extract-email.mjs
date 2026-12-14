import {
  ExtractEmailToolInputSchema,
  mergeExtractInput,
} from "../lib/email-extract-fields.mjs";
import { ok, fail } from "../lib/mcp-response.mjs";

/**
 * @param {import('@modelcontextprotocol/sdk/server/mcp.js').McpServer} server
 * @param {{ audit: (e: object) => void }} deps
 */
export function registerExtractEmail(server, { audit }) {
  server.registerTool(
    "extract_email",
    {
      description:
        "Extrai campos estruturados de um e-mail (MIME/raw ou overrides). Todos os campos aceitam null; parcial OK. Não inventa IDs.",
      inputSchema: ExtractEmailToolInputSchema.shape,
    },
    async (input) => {
      try {
        const extracted = mergeExtractInput(input);
        audit({
          tool: "extract_email",
          order_id: extracted.order_id,
          customer_id: extracted.customer_id,
          intent: extracted.intent,
        });
        return ok(extracted);
      } catch (e) {
        return fail(String(e?.message || e));
      }
    },
  );
}
