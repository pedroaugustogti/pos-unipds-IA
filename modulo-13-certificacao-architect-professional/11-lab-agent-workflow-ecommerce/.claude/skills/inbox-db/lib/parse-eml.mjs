import { simpleParser } from "mailparser";

function classify(subject, body) {
  const text = `${subject}\n${body}`.toLowerCase();
  if (/(reembolso|refund|cancelamento|cancelar)/.test(text)) return "refund";
  if (/(pagamento|payment|cartão|cartao|recusado)/.test(text)) return "payment_status";
  return "other";
}

function extractId(pattern, text) {
  const m = text.match(pattern);
  return m ? m[0].toUpperCase() : null;
}

/**
 * @param {Buffer} raw
 * @param {string} [sourceFilename]
 */
export async function parseEmlBuffer(raw, sourceFilename) {
  const parsed = await simpleParser(raw);
  const subject = parsed.subject || "";
  const body = typeof parsed.text === "string" ? parsed.text : "";
  const from =
    parsed.from?.text ||
    (Array.isArray(parsed.from?.value) && parsed.from.value[0]?.address) ||
    "";
  const to =
    parsed.to?.text ||
    (Array.isArray(parsed.to?.value) && parsed.to.value[0]?.address) ||
    "";
  const haystack = `${subject}\n${body}`;

  return {
    sourceFilename: sourceFilename || null,
    messageId: parsed.messageId || null,
    fromAddr: String(from),
    toAddr: String(to),
    subject,
    bodyText: body.trim(),
    preview: body.trim().slice(0, 280),
    rawEml: raw,
    intent: classify(subject, body),
    orderId: extractId(/ORD-\d+/i, haystack),
    customerId: extractId(/CUS-\d+/i, haystack),
    receivedAt: parsed.date ? parsed.date.toISOString() : null,
  };
}
