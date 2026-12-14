import { z } from "zod";
import { redactFields, redactText } from "../lib/pii.mjs";
import { ok, fail } from "../lib/mcp-response.mjs";

const KindEnum = z.enum(["email", "cpf", "phone", "card"]);
const ModeEnum = z.enum(["mask", "redact"]);

/**
 * @param {import('@modelcontextprotocol/sdk/server/mcp.js').McpServer} server
 * @param {{ audit: (e: object) => void }} deps
 */
export function registerRedactPii(server, { audit }) {
  server.registerTool(
    "redact_pii",
    {
      description:
        "Mascara/redige PII (e-mail, CPF, telefone, cartão) em texto ou campos. Use ANTES de drafts ao cliente, support_message, logs/audit em disco. mode=mask (parcial) | redact ([EMAIL]/[CPF]). Não inventa dados.",
      inputSchema: {
        text: z
          .string()
          .optional()
          .describe("Texto livre (corpo de e-mail, draft, log line)"),
        fields: z
          .record(z.union([z.string(), z.number(), z.boolean()]))
          .optional()
          .describe(
            "Campos estruturados (email, customer_email, cpf, phone, …) a mascarar",
          ),
        kinds: z
          .array(KindEnum)
          .optional()
          .describe("Tipos a detectar no text (default: email,cpf,phone,card)"),
        mode: ModeEnum.optional().describe("mask (default) | redact"),
      },
    },
    async ({ text, fields, kinds, mode }) => {
      try {
        if (text == null && (fields == null || !Object.keys(fields).length)) {
          return fail("Informe text e/ou fields");
        }
        const m = mode === "redact" ? "redact" : "mask";
        const kindList = kinds?.length
          ? kinds
          : ["email", "cpf", "phone", "card"];

        /** @type {Record<string, number>} */
        const findings = { email: 0, cpf: 0, phone: 0, card: 0 };
        let redacted_text = null;
        let redacted_fields = null;

        if (text != null) {
          const r = redactText(text, { kinds: kindList, mode: m });
          redacted_text = r.text;
          for (const k of Object.keys(r.findings)) findings[k] += r.findings[k];
        }
        if (fields && Object.keys(fields).length) {
          const normalized = Object.fromEntries(
            Object.entries(fields).map(([k, v]) => [k, v == null ? "" : String(v)]),
          );
          const r = redactFields(normalized, { mode: m });
          redacted_fields = r.fields;
          for (const k of Object.keys(r.findings)) findings[k] += r.findings[k];
        }

        const total = Object.values(findings).reduce((a, b) => a + b, 0);
        audit({
          tool: "redact_pii",
          mode: m,
          findings,
          total,
          // sem plaintext
        });

        return ok({
          mode: m,
          redacted_text,
          redacted_fields,
          findings,
          total,
        });
      } catch (e) {
        return fail(String(e?.message || e));
      }
    },
  );
}
