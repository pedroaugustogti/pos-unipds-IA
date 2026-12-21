/**
 * Extrai texto legível de .eml / MIME (Subject + body).
 * Evita preview só com headers Cloudflare/Received.
 */
export function extractReadableEmailText(raw) {
  const s = String(raw || "").replace(/\r\n/g, "\n");
  const subject = (s.match(/^Subject:\s*(.+)$/im) || [])[1]?.trim() || "";

  let body = "";
  const plain = s.match(
    /Content-Type:\s*text\/plain[\s\S]*?\n\n([\s\S]*?)(?=\n--|\nContent-Type:|$)/i,
  );
  if (plain?.[1]) {
    body = plain[1];
  } else {
    const parts = s.split(/\n\n/);
    if (parts.length > 1) {
      // pula bloco de headers iniciais; pega o maior chunk sem "Received:"
      body = parts
        .slice(1)
        .filter((p) => !/^Received:/im.test(p) && !/^ARC-/im.test(p))
        .sort((a, b) => b.length - a.length)[0] || parts.slice(1).join("\n\n");
    } else {
      body = s;
    }
  }

  // QP só se MIME indicar ou soft-break `=\n` — evita comer `E2E_RUN=delay…`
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

  return [subject, body].filter(Boolean).join("\n\n");
}

export function classifyIntent(text) {
  const t = String(text || "").toLowerCase();
  // Negação explícita de reembolso → pagamento tem prioridade
  if (/n[aã]o pe[cç]o reembolso/.test(t) && !/(atraso|demora|entrega)/.test(t)) {
    return "payment_status";
  }
  if (
    /(produto errado|item errado|wrong.?item|defeito|defect|danificad|damaged|faltou|missing.?item|quebrado)/.test(
      t,
    )
  ) {
    return "product_issue";
  }
  if (
    /(atraso|atrasad|delayed|n[aã]o chegou|nao chegou|demora(da)? (na )?entrega|delivery.?delay|motivo da demora)/.test(
      t,
    )
  ) {
    return "delivery_delay";
  }
  if (/(pagamento|payment|cartão|cartao|recusado)/.test(t) && !/(reembolso|refund)/.test(t)) {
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
  return "other";
}

export function extractOrderId(text) {
  const m =
    String(text || "").match(/ORD-\d+/i) ||
    String(text || "").match(/\bpedido\s+(\d{4,})\b/i) ||
    String(text || "").match(/\border\s+#?(\d{4,})\b/i) ||
    String(text || "").match(/\border[_\s-]?id[:\s]+(\d{4,})\b/i);
  if (!m) return null;
  if (m[0].toUpperCase().startsWith("ORD-")) return m[0].toUpperCase();
  return m[1] || m[0];
}

export function extractCustomerId(text) {
  const m = String(text || "").match(/CUS-\d+/i);
  return m ? m[0].toUpperCase() : null;
}

export function snippet(text, max = 80) {
  const s = String(text || "").replace(/\s+/g, " ").trim();
  if (s.length <= max) return s;
  return `${s.slice(0, max - 1)}…`;
}

export function preview(text, max = 500) {
  const s = String(text || "").trim();
  if (s.length <= max) return s;
  return `${s.slice(0, max - 1)}…`;
}
