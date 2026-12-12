import { createHash } from "node:crypto";
import { z } from "zod";
import {
  ExtractEmailToolInputSchema,
  mergeExtractInput,
} from "../lib/email-extract.mjs";
import { ok, fail } from "../lib/response.mjs";
import {
  findCustomer,
  findOrder,
  processRefund,
  verifyPayment,
} from "../domain/commerce.mjs";
import {
  reportDeliveryDelay,
  reportProductIssue,
} from "../domain/support.mjs";
import { sendSupportEmail } from "../domain/send-email.mjs";

function refundKey({ order_id, reason_id, amount_cents }) {
  return (
    "refund:" +
    createHash("sha256")
      .update(`${order_id}|${reason_id}|${amount_cents}`)
      .digest("hex")
  );
}

function deliveryKey({ order_id, claimed_delay_days, customer_note }) {
  return (
    "delivery:" +
    createHash("sha256")
      .update(
        `${order_id}|${claimed_delay_days ?? ""}|${customer_note ?? ""}`,
      )
      .digest("hex")
      .slice(0, 24)
  );
}

function productIssueKey({ order_id, issue_type, sku, qty }) {
  return (
    "product:" +
    createHash("sha256")
      .update(`${order_id}|${issue_type}|${sku ?? ""}|${qty ?? ""}`)
      .digest("hex")
      .slice(0, 24)
  );
}

/**
 * @param {import('@modelcontextprotocol/sdk/server/mcp.js').McpServer} server
 * @param {{
 *   audit: (e: object) => void,
 *   deliverySlaDays: number,
 *   emailSend: object,
 *   inboxPostgres: object,
 * }} deps
 */
export function registerEcommerceTools(
  server,
  { audit, deliverySlaDays, emailSend, inboxPostgres },
) {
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

  server.registerTool(
    "verify_payment",
    {
      description:
        "Verifica pagamento do pedido EverShop (payment_status + payment_transaction). Status lab: captured/pending/failed/refunded.",
      inputSchema: {
        order_id: z
          .string()
          .describe("order_number, ORD-10001, uuid ou id numérico"),
      },
    },
    async ({ order_id }) => {
      try {
        const payment = await verifyPayment(order_id);
        if (!payment) return fail(`Pagamento para ${order_id} não encontrado`);
        audit({
          tool: "verify_payment",
          order_id: payment.order_id,
          payment_id: payment.id,
          status: payment.status,
        });
        return ok(payment);
      } catch (e) {
        return fail(String(e?.message || e));
      }
    },
  );

  server.registerTool(
    "process_refund",
    {
      description:
        "Reembolso idempotente no EverShop (payment_transaction refund + payment_status). Host aplica HITL se amount_cents > limiar. Aceita COD pending/paid.",
      inputSchema: {
        order_id: z.string().describe("order_number / uuid / id"),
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
        });
        return ok(result);
      } catch (e) {
        return fail(String(e?.message || e));
      }
    },
  );

  server.registerTool(
    "report_delivery_delay",
    {
      description:
        "Abre/consulta caso de atraso na entrega (shipment + SLA). Idempotente. Retorna assessment e recommended_actions. Não reembolsa — use process_refund se necessário.",
      inputSchema: {
        order_id: z.string().describe("order_number / uuid / id"),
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
        });
        return ok(result);
      } catch (e) {
        return fail(String(e?.message || e));
      }
    },
  );

  server.registerTool(
    "report_product_issue",
    {
      description:
        "Abre/consulta caso de produto errado, defeito, danificado ou faltante. Idempotente. Sugere replacement/refund; reembolso via process_refund.",
      inputSchema: {
        order_id: z.string().describe("order_number / uuid / id"),
        issue_type: z
          .enum(["wrong_item", "defect", "damaged", "missing_item"])
          .describe("Tipo do problema"),
        sku: z.string().optional().describe("SKU do item (deve existir no pedido)"),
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
        });
        return ok(result);
      } catch (e) {
        return fail(String(e?.message || e));
      }
    },
  );

  server.registerTool(
    "send_email",
    {
      description:
        "Responde e-mail do cliente (reply-only). From=suporte@. Exige email_id do inbound real (Gmail→Routing). Nunca inicia fio. Auto In-Reply-To. Idempotente.",
      inputSchema: {
        to: z
          .string()
          .email()
          .describe("Destinatário = From do inbound (cliente)"),
        subject: z
          .string()
          .min(1)
          .describe("Assunto Re: <assunto original>"),
        body: z
          .string()
          .min(1)
          .describe("Corpo texto multilinha (obrigatório)"),
        html: z.string().optional().describe("Corpo HTML opcional"),
        reply_to: z.string().email().optional(),
        email_id: z
          .string()
          .uuid()
          .describe("UUID do e-mail inbound (obrigatório — reply-only)"),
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
        });
        return ok(result);
      } catch (e) {
        return fail(String(e?.message || e));
      }
    },
  );
}
