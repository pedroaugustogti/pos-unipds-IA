#!/usr/bin/env node
/**
 * MCP ecommerce (stdio) — tools mock para o lab CCAR-P.
 * Tools: lookup_customer, lookup_order, verify_payment, process_refund
 */
import { createHash } from "node:crypto";
import { readFileSync, writeFileSync, mkdirSync, existsSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { McpServer } from "@modelcontextprotocol/sdk/server/mcp.js";
import { StdioServerTransport } from "@modelcontextprotocol/sdk/server/stdio.js";
import { z } from "zod";
import {
  ExtractEmailToolInputSchema,
  mergeExtractInput,
} from "./lib/email-extract.mjs";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "..");
const storePath = resolve(root, process.env.ECOM_STORE_PATH || "./data/store.json");
const auditDir = resolve(root, process.env.ECOM_AUDIT_DIR || "./data/audit");

function loadStore() {
  return JSON.parse(readFileSync(storePath, "utf8"));
}

function saveStore(store) {
  writeFileSync(storePath, JSON.stringify(store, null, 2) + "\n", "utf8");
}

function audit(event) {
  mkdirSync(auditDir, { recursive: true });
  const line = JSON.stringify({ ...event, ts: new Date().toISOString() }) + "\n";
  writeFileSync(resolve(auditDir, "mcp-tools.jsonl"), line, { flag: "a" });
}

function refundKey({ order_id, reason_id, amount_cents }) {
  return (
    "refund:" +
    createHash("sha256")
      .update(`${order_id}|${reason_id}|${amount_cents}`)
      .digest("hex")
  );
}

function ok(payload) {
  return {
    content: [{ type: "text", text: JSON.stringify(payload, null, 2) }],
    structuredContent: payload,
  };
}

function fail(message) {
  return {
    isError: true,
    content: [{ type: "text", text: message }],
  };
}

const server = new McpServer({
  name: "acme-ecommerce",
  version: "1.0.0",
});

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
      "Busca cliente por customer_id ou e-mail. Somente leitura. Não processa refund.",
    inputSchema: {
      customer_id: z.string().optional().describe("Ex.: CUS-001"),
      email: z.string().email().optional().describe("E-mail cadastrado"),
    },
  },
  async ({ customer_id, email }) => {
    const store = loadStore();
    let customer;
    if (customer_id) customer = store.customers[customer_id];
    else if (email) {
      customer = Object.values(store.customers).find((c) => c.email === email);
    } else return fail("Informe customer_id ou email");
    if (!customer) return fail("Cliente não encontrado");
    audit({ tool: "lookup_customer", customer_id: customer.id });
    return ok(customer);
  },
);

server.registerTool(
  "lookup_order",
  {
    description:
      "Busca pedido por order_id (status, total, itens, customer_id). Não processa refund.",
    inputSchema: {
      order_id: z.string().describe("Ex.: ORD-1001"),
    },
  },
  async ({ order_id }) => {
    const store = loadStore();
    const order = store.orders[order_id];
    if (!order) return fail(`Pedido ${order_id} não encontrado`);
    audit({ tool: "lookup_order", order_id });
    return ok(order);
  },
);

server.registerTool(
  "verify_payment",
  {
    description:
      "Verifica pagamento vinculado ao order_id (captured/failed). Somente leitura.",
    inputSchema: {
      order_id: z.string().describe("Ex.: ORD-1001"),
    },
  },
  async ({ order_id }) => {
    const store = loadStore();
    const payment = Object.values(store.payments).find((p) => p.order_id === order_id);
    if (!payment) return fail(`Pagamento para ${order_id} não encontrado`);
    audit({ tool: "verify_payment", order_id, payment_id: payment.id, status: payment.status });
    return ok(payment);
  },
);

server.registerTool(
  "process_refund",
  {
    description:
      "Executa reembolso idempotente. Host deve aplicar HITL se amount_cents > limiar. Exige payment captured.",
    inputSchema: {
      order_id: z.string(),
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
    const store = loadStore();
    const order = store.orders[args.order_id];
    if (!order) return fail(`Pedido ${args.order_id} não encontrado`);
    if (order.currency !== args.currency) {
      return fail(`Currency mismatch: order=${order.currency} arg=${args.currency}`);
    }
    if (args.amount_cents > order.total_cents) {
      return fail("amount_cents maior que total do pedido");
    }
    const payment = Object.values(store.payments).find((p) => p.order_id === args.order_id);
    if (!payment || payment.status !== "captured") {
      return fail("Refund só com pagamento captured");
    }

    const key = args.idempotency_key || refundKey(args);
    const existing = store.refunds[key];
    if (existing) {
      audit({ tool: "process_refund", replayed: true, key, refund_id: existing.refund_id });
      return ok({ ...existing, replayed: true, idempotency_key: key });
    }

    const refund = {
      refund_id: `REF-${Date.now()}`,
      order_id: args.order_id,
      payment_id: payment.id,
      amount_cents: args.amount_cents,
      currency: args.currency,
      reason_id: args.reason_id,
      status: "succeeded",
      created_at: new Date().toISOString(),
    };
    store.refunds[key] = refund;
    saveStore(store);
    audit({ tool: "process_refund", replayed: false, key, refund_id: refund.refund_id });
    return ok({ ...refund, replayed: false, idempotency_key: key });
  },
);

const transport = new StdioServerTransport();
await server.connect(transport);
