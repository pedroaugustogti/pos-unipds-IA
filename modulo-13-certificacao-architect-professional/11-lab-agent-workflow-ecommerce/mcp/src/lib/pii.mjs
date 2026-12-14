/**
 * Máscara / redação de PII (BR) para drafts, logs e audit sem plaintext completo.
 */

const EMAIL_RE =
  /[a-zA-Z0-9.!#$%&'*+/=?^_`{|}~-]+@[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?(?:\.[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?)+/g;

const CPF_RE = /\b\d{3}\.?\d{3}\.?\d{3}-?\d{2}\b/g;

/** BR: (11) 98765-4321, 11987654321, +55 11 98765-4321 */
const PHONE_RE =
  /(?:\+?55\s?)?(?:\(?\d{2}\)?\s?)?(?:9\s?)?\d{4}[-\s]?\d{4}\b/g;

const CARD_RE = /\b(?:\d[ -]*?){13,19}\b/g;

/** @typedef {'email'|'cpf'|'phone'|'card'} PiiKind */
/** @typedef {'mask'|'redact'} PiiMode */

/**
 * @param {string} email
 * @param {PiiMode} [mode]
 */
export function maskEmail(email, mode = "mask") {
  const s = String(email || "").trim();
  if (!s.includes("@")) return mode === "redact" ? "[EMAIL]" : s;
  if (mode === "redact") return "[EMAIL]";
  const [local, domain] = s.split("@");
  const localMask =
    local.length <= 1 ? "*" : `${local[0]}${"*".repeat(Math.min(local.length - 1, 6))}`;
  const parts = domain.split(".");
  const dom =
    parts.length >= 2
      ? `${parts[0][0] || "*"}***.${parts.slice(1).join(".")}`
      : "***";
  return `${localMask}@${dom}`;
}

/**
 * @param {string} cpf
 * @param {PiiMode} [mode]
 */
export function maskCpf(cpf, mode = "mask") {
  const digits = String(cpf || "").replace(/\D/g, "");
  if (digits.length !== 11) {
    return mode === "redact" ? "[CPF]" : String(cpf);
  }
  if (mode === "redact") return "[CPF]";
  return `***.***.***-${digits.slice(-2)}`;
}

/**
 * @param {string} phone
 * @param {PiiMode} [mode]
 */
export function maskPhone(phone, mode = "mask") {
  const digits = String(phone || "").replace(/\D/g, "");
  if (digits.length < 8) {
    return mode === "redact" ? "[PHONE]" : String(phone);
  }
  if (mode === "redact") return "[PHONE]";
  const last4 = digits.slice(-4);
  const ddd = digits.length >= 10 ? digits.slice(-11, -9) || digits.slice(0, 2) : "";
  return ddd ? `(${ddd}) *****-${last4}` : `*****-${last4}`;
}

/**
 * @param {string} card
 * @param {PiiMode} [mode]
 */
export function maskCard(card, mode = "mask") {
  const digits = String(card || "").replace(/\D/g, "");
  if (digits.length < 13 || digits.length > 19) {
    return mode === "redact" ? "[CARD]" : String(card);
  }
  if (mode === "redact") return "[CARD]";
  return `****-****-****-${digits.slice(-4)}`;
}

/**
 * @param {string} value
 * @param {PiiKind} kind
 * @param {PiiMode} mode
 */
export function maskByKind(value, kind, mode = "mask") {
  switch (kind) {
    case "email":
      return maskEmail(value, mode);
    case "cpf":
      return maskCpf(value, mode);
    case "phone":
      return maskPhone(value, mode);
    case "card":
      return maskCard(value, mode);
    default:
      return String(value ?? "");
  }
}

/**
 * @param {string} text
 * @param {{ kinds?: PiiKind[], mode?: PiiMode }} [opts]
 * @returns {{ text: string, findings: Record<PiiKind, number> }}
 */
export function redactText(text, opts = {}) {
  const mode = opts.mode === "redact" ? "redact" : "mask";
  const kinds = new Set(
    opts.kinds?.length ? opts.kinds : ["email", "cpf", "phone", "card"],
  );
  /** @type {Record<string, number>} */
  const findings = { email: 0, cpf: 0, phone: 0, card: 0 };
  let out = String(text ?? "");

  if (kinds.has("email")) {
    out = out.replace(EMAIL_RE, (m) => {
      findings.email += 1;
      return maskEmail(m, mode);
    });
  }
  if (kinds.has("cpf")) {
    out = out.replace(CPF_RE, (m) => {
      findings.cpf += 1;
      return maskCpf(m, mode);
    });
  }
  if (kinds.has("phone")) {
    out = out.replace(PHONE_RE, (m) => {
      const digits = m.replace(/\D/g, "");
      // evita CPF / CEP / order ids curtos
      if (digits.length < 10 || digits.length > 13) return m;
      findings.phone += 1;
      return maskPhone(m, mode);
    });
  }
  if (kinds.has("card")) {
    out = out.replace(CARD_RE, (m) => {
      const digits = m.replace(/\D/g, "");
      if (digits.length < 13 || digits.length > 19) return m;
      // Luhn light: skip all-same digit noise
      if (/^(\d)\1+$/.test(digits)) return m;
      findings.card += 1;
      return maskCard(m, mode);
    });
  }

  return { text: out, findings: /** @type {Record<PiiKind, number>} */ (findings) };
}

/**
 * Máscara campos estruturados conhecidos (não varre nested arbitrário).
 * @param {Record<string, unknown>} fields
 * @param {{ mode?: PiiMode, fieldKinds?: Record<string, PiiKind> }} [opts]
 */
export function redactFields(fields, opts = {}) {
  const mode = opts.mode === "redact" ? "redact" : "mask";
  const defaults = {
    email: "email",
    customer_email: "email",
    from_email: "email",
    claimant_email: "email",
    cpf: "cpf",
    document: "cpf",
    phone: "phone",
    telefone: "phone",
    mobile: "phone",
    card: "card",
    pan: "card",
  };
  const map = { ...defaults, ...(opts.fieldKinds || {}) };
  /** @type {Record<string, string>} */
  const redacted = {};
  /** @type {Record<string, number>} */
  const findings = { email: 0, cpf: 0, phone: 0, card: 0 };

  for (const [key, raw] of Object.entries(fields || {})) {
    if (raw == null) {
      redacted[key] = "";
      continue;
    }
    const kind = map[key];
    if (kind) {
      redacted[key] = maskByKind(String(raw), kind, mode);
      findings[kind] += 1;
    } else {
      const r = redactText(String(raw), { mode });
      redacted[key] = r.text;
      for (const k of Object.keys(r.findings)) {
        findings[k] += r.findings[k];
      }
    }
  }
  return { fields: redacted, findings };
}
