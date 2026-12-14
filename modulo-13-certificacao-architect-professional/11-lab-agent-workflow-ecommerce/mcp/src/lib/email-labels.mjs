/**
 * Labels PT-BR para valores crus de DB em templates de e-mail.
 */

const PAYMENT_METHOD = {
  cod: "Pagamento na entrega",
  cashondelivery: "Pagamento na entrega",
  cash_on_delivery: "Pagamento na entrega",
  pix: "PIX",
  credit_card: "Cartão de crédito",
  debit_card: "Cartão de débito",
  boleto: "Boleto",
  stripe: "Cartão (Stripe)",
  paypal: "PayPal",
};

const PAYMENT_STATUS = {
  cod_pending: "Aguardando pagamento",
  cod_captured: "Pago",
  pending: "Pendente",
  processing: "Em processamento",
  paid: "Pago",
  captured: "Pago",
  authorized: "Autorizado",
  failed: "Falhou",
  canceled: "Cancelado",
  cancelled: "Cancelado",
  refunded: "Reembolsado",
  partially_refunded: "Parcialmente reembolsado",
};

const SHIPMENT_STATUS = {
  pending: "Aguardando envio",
  processing: "Em preparação",
  packing: "Em embalagem",
  shipped: "Enviado",
  delivering: "Em trânsito",
  delivered: "Entregue",
  canceled: "Cancelado",
  cancelled: "Cancelado",
  returned: "Devolvido",
};

const ASSESSMENT = {
  awaiting_fulfillment: "Aguardando despacho",
  fulfillment_delayed: "Despacho atrasado",
  in_transit: "Em trânsito",
  delivered: "Entregue",
  overdue: "Fora do SLA",
  within_sla: "Dentro do prazo",
};

const REFUND_STATUS = {
  under_review: "Em análise",
  pending: "Pendente",
  approved: "Aprovado",
  processing: "Em processamento",
  completed: "Concluído",
  succeeded: "Concluído",
  partially_refunded: "Reembolso parcial",
  refunded: "Reembolsado",
  rejected: "Recusado",
  cancelled: "Cancelado",
  canceled: "Cancelado",
};

const REFUND_REASON = {
  solicitacao_cliente: "Solicitação do cliente",
  customer_request: "Solicitação do cliente",
  delayed_delivery: "Atraso na entrega",
  defective: "Produto com defeito",
  defect: "Produto com defeito",
  damaged: "Produto danificado",
  wrong_item: "Item incorreto",
  not_received: "Não recebido",
  other: "Outro",
};

/**
 * @param {unknown} value
 * @param {Record<string, string>} map
 */
function lookup(value, map) {
  const raw = String(value ?? "").trim();
  if (!raw || raw === "—" || raw === "-") return "—";
  const key = raw.toLowerCase().replace(/\s+/g, "_");
  if (map[key]) return map[key];
  if (map[raw.toLowerCase()]) return map[raw.toLowerCase()];
  // já legível (espaços / maiúsculas) — mantém
  if (/[A-ZÁÉÍÓÚÂÊÔÃÕÇ]/.test(raw) || /\s/.test(raw)) return raw;
  return humanizeSnake(raw);
}

/** snake_case / kebab → Título legível (fallback). */
function humanizeSnake(raw) {
  return String(raw)
    .replace(/[_-]+/g, " ")
    .trim()
    .replace(/\b\w/g, (c) => c.toUpperCase());
}

/**
 * @param {unknown} amount reais (number|string) ou já formatado
 */
export function formatBrl(amount) {
  if (amount == null || amount === "" || amount === "—") return "—";
  const s = String(amount).trim();
  if (/^r\$\s*/i.test(s)) return s.replace(/^r\$\s*/i, "R$ ");
  const n = Number(String(s).replace(",", "."));
  if (!Number.isFinite(n)) return s;
  return n.toLocaleString("pt-BR", {
    style: "currency",
    currency: "BRL",
  });
}

export function labelPaymentMethod(v) {
  return lookup(v, PAYMENT_METHOD);
}

export function labelPaymentStatus(v) {
  return lookup(v, PAYMENT_STATUS);
}

export function labelShipmentStatus(v) {
  return lookup(v, SHIPMENT_STATUS);
}

export function labelAssessment(v) {
  return lookup(v, ASSESSMENT);
}

export function labelRefundStatus(v) {
  return lookup(v, REFUND_STATUS);
}

export function labelRefundReason(v) {
  return lookup(v, REFUND_REASON);
}

/**
 * @param {unknown} tracking
 */
export function labelTracking(tracking) {
  const raw = String(tracking ?? "").trim();
  if (!raw || raw === "—" || raw === "-" || raw.toLowerCase() === "null") {
    return "Indisponível";
  }
  return raw;
}

/**
 * Nome para saudação "Olá …" — nunca e-mail.
 * Preferência: full_name → name → shipping_recipient → given+family → "cliente".
 * @param {object|null|undefined} order
 * @param {string} [fallback="cliente"]
 */
export function resolveCustomerGreetingName(order, fallback = "cliente") {
  const email = String(order?.customer_email || order?.email || "")
    .trim()
    .toLowerCase();
  const given = String(order?.shipping_given_name || order?.given_name || "").trim();
  const family = String(
    order?.shipping_family_name || order?.family_name || "",
  ).trim();
  const composed = [given, family].filter(Boolean).join(" ").trim();

  const candidates = [
    order?.customer_full_name,
    order?.customer_name,
    order?.shipping_recipient,
    order?.recipient,
    composed || null,
    order?.full_name,
    order?.name,
  ];

  for (const c of candidates) {
    const name = String(c ?? "").trim();
    if (!name) continue;
    if (name.includes("@")) continue;
    if (email && name.toLowerCase() === email) continue;
    return name;
  }
  return fallback;
}

/**
 * @param {unknown} caseId
 */
export function labelCaseId(caseId) {
  const raw = String(caseId ?? "").trim();
  if (!raw || raw === "—") return "—";
  const m = raw.match(/^(delay|refund|pay|payment|delivery)[-_]?(.+)$/i);
  if (!m) return raw;
  const kind = m[1].toLowerCase();
  const rest = m[2];
  const titles = {
    delay: "Atraso",
    delivery: "Entrega",
    refund: "Reembolso",
    pay: "Pagamento",
    payment: "Pagamento",
  };
  return `${titles[kind] || humanizeSnake(kind)} · ${rest}`;
}

/**
 * @param {unknown} txId
 */
export function labelTransactionId(txId) {
  const raw = String(txId ?? "").trim();
  if (!raw || raw === "—" || raw === "-") return "—";
  if (/^cod[-_]?authorize/i.test(raw)) {
    return "Autorização (pagamento na entrega)";
  }
  if (/^cod[-_]?capture/i.test(raw)) {
    return "Captura (pagamento na entrega)";
  }
  if (/authorize/i.test(raw)) return "Autorização";
  if (/capture/i.test(raw)) return "Captura";
  if (raw.length > 36) return `${raw.slice(0, 20)}…`;
  return raw;
}

/**
 * @param {unknown} days
 */
export function labelSlaDays(days) {
  const raw = String(days ?? "").trim();
  if (!raw || raw === "—") return "—";
  if (/dia/i.test(raw)) return raw;
  const n = Number(raw);
  if (!Number.isFinite(n)) return raw;
  return n === 1 ? "1 dia" : `${n} dias`;
}

/**
 * Aplica labels legíveis nas vars de template (imutável).
 * @param {Record<string, unknown>} vars
 */
export function humanizeEmailTemplateVars(vars) {
  const v = { ...(vars || {}) };

  if ("payment_method" in v) v.payment_method = labelPaymentMethod(v.payment_method);
  if ("payment_status" in v) v.payment_status = labelPaymentStatus(v.payment_status);
  if ("payment_amount" in v) v.payment_amount = formatBrl(v.payment_amount);
  if ("payment_transaction_id" in v) {
    v.payment_transaction_id = labelTransactionId(v.payment_transaction_id);
  }

  if ("shipment_status" in v) {
    v.shipment_status = labelShipmentStatus(v.shipment_status);
  }
  if ("assessment" in v) v.assessment = labelAssessment(v.assessment);
  if ("sla_days" in v) v.sla_days = labelSlaDays(v.sla_days);
  if ("tracking_code" in v) v.tracking_code = labelTracking(v.tracking_code);

  if ("refund_status" in v) v.refund_status = labelRefundStatus(v.refund_status);
  if ("refund_amount" in v) v.refund_amount = formatBrl(v.refund_amount);
  if ("refund_reason" in v) v.refund_reason = labelRefundReason(v.refund_reason);

  if ("case_id" in v) v.case_id = labelCaseId(v.case_id);
  if ("order_total" in v && !/^r\$/i.test(String(v.order_total || ""))) {
    v.order_total = formatBrl(v.order_total);
  }

  if (typeof v.support_message === "string") {
    v.support_message = humanizeSupportMessage(v.support_message);
  }

  return v;
}

/**
 * Substitui códigos crus conhecidos dentro de mensagens livres.
 * @param {string} msg
 */
function humanizeSupportMessage(msg) {
  let out = String(msg || "");
  const pairs = [
    ...Object.entries(PAYMENT_METHOD),
    ...Object.entries(PAYMENT_STATUS),
    ...Object.entries(SHIPMENT_STATUS),
    ...Object.entries(ASSESSMENT),
    ...Object.entries(REFUND_STATUS),
    ...Object.entries(REFUND_REASON),
  ].sort((a, b) => b[0].length - a[0].length);

  for (const [code, label] of pairs) {
    const re = new RegExp(`\\b${code.replace(/_/g, "[-_]?")}\\b`, "gi");
    out = out.replace(re, label);
  }
  return out;
}
