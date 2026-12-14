import { z } from "zod";
import { sendSupportEmail } from "../domain/email-dispatch.mjs";
import { ok, fail } from "../lib/mcp-response.mjs";

/**
 * @param {import('@modelcontextprotocol/sdk/server/mcp.js').McpServer} server
 * @param {{
 *   audit: (e: object) => void,
 *   emailSend: object,
 *   inboxPostgres: object,
 * }} deps
 */
export function registerSendEmail(server, { audit, emailSend, inboxPostgres }) {
  server.registerTool(
    "send_email",
    {
      description:
        "E-mail HTML via templates. Suporte: support-* + email_id (reply-only). support-refund EXIGE template_vars: order_number, customer_name, refund_status, refund_amount, refund_reason, case_id, support_message. support-delivery: order_number, case_id, support_message. support-payment: order_number, payment_status, payment_amount, case_id, support_message. Checkout outbound: purchase-confirmation sem email_id. Idempotente.",
      inputSchema: {
        to: z.string().email().describe("Destinatário (cliente)"),
        template: z
          .enum([
            "purchase-confirmation",
            "shipment-shipped",
            "shipment-delivered",
            "shipment-canceled",
            "payment-identified",
            "payment-refunded",
            "support-refund",
            "support-delivery",
            "support-payment",
          ])
          .optional()
          .describe(
            "HTML template. purchase/shipment-*/payment-*=outbound; support-*=reply",
          ),
        template_vars: z
          .record(z.union([z.string(), z.number(), z.boolean()]))
          .optional()
          .describe(
            "support-refund: order_number,customer_name,refund_status (under_review|approved|completed|partially_refunded),refund_amount,refund_reason (defect|damaged|wrong_item|solicitacao_cliente),case_id,support_message",
          ),
        subject: z
          .string()
          .min(1)
          .optional()
          .describe("Override assunto (default = subjects.json do template)"),
        body: z
          .string()
          .min(1)
          .optional()
          .describe("Override texto; sem template é obrigatório"),
        html: z.string().optional().describe("Override HTML do template"),
        reply_to: z.string().email().optional(),
        email_id: z
          .string()
          .uuid()
          .optional()
          .describe("UUID inbound — obrigatório em suporte/reply"),
        in_reply_to: z
          .string()
          .optional()
          .describe("Message-ID original (auto se omitido)"),
        idempotency_key: z.string().optional(),
      },
    },
    async (args) => {
      try {
        const result = await sendSupportEmail({
          ...args,
          emailSend,
          inboxPostgres,
        });
        if (result?.error) return fail(result.error);
        audit({
          tool: "send_email",
          replayed: result.replayed,
          key: result.idempotency_key,
          to: result.to,
          status: result.status,
          provider: result.provider,
          message_id: result.message_id,
          email_id: result.email_id,
          template: result.template,
        });
        return ok(result);
      } catch (e) {
        return fail(String(e?.message || e));
      }
    },
  );
}
