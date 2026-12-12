/**
 * Schema + extract determinístico de e-mail (todos os campos aceitam null).
 */
import { z } from "zod";

export const EmailIntentSchema = z
  .enum([
    "refund",
    "payment_status",
    "order_inquiry",
    "delivery_delay",
    "product_issue",
    "other",
  ])
  .nullable();

/** Campos estruturados — todos nullable (parcial OK). */
export const EmailExtractSchema = z.object({
  subject: z.string().nullable().describe("Assunto"),
  from: z.string().nullable().describe("Remetente"),
  to: z.string().nullable().describe("Destinatário"),
  message_id: z.string().nullable().describe("Message-ID"),
  date: z.string().nullable().describe("Date header ISO ou raw"),
  body: z.string().nullable().describe("Corpo texto legível"),
  order_id: z.string().nullable().describe("Ex.: ORD-1001"),
  customer_id: z.string().nullable().describe("Ex.: CUS-001"),
  intent: EmailIntentSchema.describe(
    "refund | payment_status | order_inquiry | delivery_delay | product_issue | other",
  ),
  e2e_run: z.string().nullable().describe("Marcador E2E_RUN se houver"),
  notes: z.string().nullable().describe("Observação curta do extrator"),
});

/** Input da tool: raw opcional + mesmos campos (override / fill pelo modelo). */
export const ExtractEmailToolInputSchema = EmailExtractSchema.extend({
  raw: z
    .string()
    .nullable()
    .describe("MIME/raw completo; se informado, preenche o detectável antes dos overrides"),
});

/**
 * @param {unknown} input
 * @returns {z.infer<typeof EmailExtractSchema>}
 */
export function emptyExtract() {
  return {
    subject: null,
    from: null,
    to: null,
    message_id: null,
    date: null,
    body: null,
    order_id: null,
    customer_id: null,
    intent: null,
    e2e_run: null,
    notes: null,
  };
}

/**
 * @param {string|null|undefined} raw
 * @returns {z.infer<typeof EmailExtractSchema>}
 */
export function extractEmailFields(raw) {
  const out = emptyExtract();
  if (raw == null || raw === "") return out;

  const s = String(raw).replace(/\r\n/g, "\n");

  out.subject = header(s, "Subject");
  out.from = header(s, "From");
  out.to = header(s, "To");
  out.message_id = header(s, "Message-ID") || header(s, "Message-Id");
  out.date = header(s, "Date");
  out.body = extractBody(s);

  const hay = [out.subject, out.body].filter(Boolean).join("\n");
  out.order_id = (hay.match(/ORD-\d+/i) || [])[0]?.toUpperCase() ?? null;
  out.customer_id = (hay.match(/CUS-\d+/i) || [])[0]?.toUpperCase() ?? null;
  out.e2e_run = (hay.match(/E2E_RUN=([^\s]+)/i) || [])[1] ?? null;
  out.intent = classifyIntent(hay);

  return EmailExtractSchema.parse(out);
}

/**
 * Merge: base (raw) + overrides do modelo (null = não sobrescreve).
 * @param {z.infer<typeof ExtractEmailToolInputSchema>} input
 */
export function mergeExtractInput(input) {
  const parsed = ExtractEmailToolInputSchema.parse(normalizeNulls(input));
  const base = extractEmailFields(parsed.raw);
  const keys = Object.keys(emptyExtract());
  /** @type {Record<string, unknown>} */
  const merged = { ...base };
  for (const k of keys) {
    if (parsed[k] !== undefined && parsed[k] !== null) {
      merged[k] = parsed[k];
    }
  }
  return EmailExtractSchema.parse(merged);
}

function normalizeNulls(input) {
  if (!input || typeof input !== "object") return input;
  const out = { ...input };
  for (const [k, v] of Object.entries(out)) {
    if (v === undefined) out[k] = null;
  }
  return out;
}

function header(raw, name) {
  const re = new RegExp(`^${name}:\\s*(.+)$`, "im");
  const m = raw.match(re);
  return m ? decodeMimeWord(m[1].trim()) : null;
}

function extractBody(s) {
  const plain = s.match(
    /Content-Type:\s*text\/plain[\s\S]*?\n\n([\s\S]*?)(?=\n--|\nContent-Type:|$)/i,
  );
  let body = "";
  if (plain?.[1]) {
    body = plain[1];
  } else {
    const parts = s.split(/\n\n/);
    if (parts.length > 1) {
      body =
        parts
          .slice(1)
          .filter((p) => !/^Received:/im.test(p) && !/^ARC-/im.test(p))
          .sort((a, b) => b.length - a.length)[0] || parts.slice(1).join("\n\n");
    } else {
      body = s;
    }
  }
  // QP só se o MIME indicar ou houver soft-break `=\n` — evita comer `E2E_RUN=...`
  const looksQp =
    /Content-Transfer-Encoding:\s*quoted-printable/i.test(s) || /=\r?\n/.test(body);
  if (looksQp) {
    body = body
      .replace(/=\r?\n/g, "")
      .replace(/=([0-9A-F]{2})/gi, (_, h) =>
        String.fromCharCode(parseInt(h, 16)),
      );
  }
  body = body.replace(/\s+/g, " ").trim();
  return body || null;
}

function decodeMimeWord(v) {
  return v.replace(/=\?([^?]+)\?([bq])\?([^?]+)\?=/gi, (_, _cs, enc, text) => {
    if (enc.toLowerCase() === "b") {
      try {
        return Buffer.from(text, "base64").toString("utf8");
      } catch {
        return text;
      }
    }
    return text.replace(/_/g, " ").replace(/=([0-9A-F]{2})/gi, (__, h) =>
      String.fromCharCode(parseInt(h, 16)),
    );
  });
}

function classifyIntent(text) {
  const t = String(text || "").toLowerCase();
  if (/n[aã]o pe[cç]o reembolso/.test(t)) return "payment_status";
  if (
    /(produto errado|item errado|wrong.?item|defeito|defect|danificad|damaged|faltou|missing.?item|quebrado)/.test(
      t,
    )
  ) {
    return "product_issue";
  }
  if (
    /(atraso|atrasad|delayed|n[aã]o chegou|nao chegou|demora(da)? (na )?entrega|delivery.?delay)/.test(
      t,
    )
  ) {
    return "delivery_delay";
  }
  if (
    /(pagamento|payment|cartão|cartao|recusado)/.test(t) &&
    !/(reembolso|refund)/.test(t)
  ) {
    return "payment_status";
  }
  if (/(reembolso|refund|cancelamento|cancelar)/.test(t)) return "refund";
  if (/(pagamento|payment|cartão|cartao|recusado)/.test(t)) return "payment_status";
  if (
    /(e2e-order|status de entrega|duvida pedido|dúvida pedido|order.?inquir|rastreio|tracking)/.test(
      t,
    )
  ) {
    return "order_inquiry";
  }
  if (!t.trim()) return null;
  return "other";
}
