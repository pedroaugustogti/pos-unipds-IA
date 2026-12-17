/**
 * Logger JSON estruturado compartilhado (sdk/ e apps/inbox-pipeline).
 *
 * Contrato de cada linha:
 *   ts, level, service, phase, trace_id, span_id, parent_span_id, case_id?, correlationId?, durationMs?, status?, ...attrs
 * - trace_id: um por e-mail/caso (32 hex, estilo OTel).
 * - span_id / parent_span_id: uma etapa (fase) ou chamada de tool/turn dentro do trace (16 hex).
 * - attrs passam por redactDeep: e-mail vira hash, CPF vira máscara, segredos viram [REDACTED_SECRET],
 *   strings longas são truncadas. Nada de corpo de e-mail ou tool_result completo.
 */
import { appendFileSync, mkdirSync } from "node:fs";
import { createHash, randomBytes } from "node:crypto";
import { dirname } from "node:path";
import { redactText } from "../../mcp/src/lib/pii.mjs";

const MAX_STRING = 300;
const MAX_DEPTH = 6;
const EMAIL_KEYS = new Set([
  "email",
  "claimant_email",
  "customer_email",
  "from_email",
  "fromEmail",
  "from",
  "to",
]);
const SECRET_RE = /\b(sk-ant-[A-Za-z0-9_-]{8,}|sk-[A-Za-z0-9_-]{16,}|Bearer\s+[A-Za-z0-9._~+/-]{12,})/g;
const SECRET_KEYS = /(api[_-]?key|token|secret|password|authorization|cookie)/i;

/** Hash curto e estável de e-mail: permite correlacionar casos sem expor o endereço. */
export function hashEmail(email) {
  const norm = String(email ?? "").trim().toLowerCase();
  return "eh_" + createHash("sha256").update("acme-lab-obs:" + norm).digest("hex").slice(0, 12);
}

/** Redação de uma string solta (CPF, telefone, cartão, e-mail, segredos). */
export function redactString(value) {
  let s = String(value ?? "");
  s = s.replace(SECRET_RE, "[REDACTED_SECRET]");
  s = redactText(s, { mode: "mask" }).text;
  if (s.length > MAX_STRING) s = s.slice(0, MAX_STRING) + `…[+${s.length - MAX_STRING}]`;
  return s;
}

/**
 * Redação recursiva de qualquer valor de log.
 * Chaves de e-mail viram hash; chaves de segredo viram [REDACTED]; o resto passa por redactString.
 * @param {unknown} value
 * @param {number} [depth]
 */
export function redactDeep(value, depth = 0) {
  if (value == null || typeof value === "number" || typeof value === "boolean") return value;
  if (typeof value === "string") return redactString(value);
  if (depth >= MAX_DEPTH) return "[truncated]";
  if (Array.isArray(value)) return value.map((v) => redactDeep(v, depth + 1));
  if (typeof value === "object") {
    const out = {};
    for (const [k, v] of Object.entries(value)) {
      if (SECRET_KEYS.test(k)) {
        out[k] = "[REDACTED]";
      } else if (EMAIL_KEYS.has(k) && typeof v === "string") {
        out[k] = v.includes("@") ? hashEmail(v) : redactString(v);
      } else {
        out[k] = redactDeep(v, depth + 1);
      }
    }
    return out;
  }
  return String(value);
}

/** Chaves de log que o schema reserva (não podem ser sobrescritas por attrs). */
const RESERVED = new Set(["ts", "level", "service", "phase", "trace_id", "span_id", "parent_span_id", "case_id"]);

export function newTraceId() {
  return randomBytes(16).toString("hex");
}

export function newSpanId() {
  return randomBytes(8).toString("hex");
}

/**
 * @param {{
 *   service: string,
 *   traceId?: string,
 *   caseId?: string | null,
 *   auditPath?: string | null,
 *   echo?: boolean,
 * }} opts
 */
export function createLogger({ service, traceId = newTraceId(), caseId = null, auditPath = null, echo = true }) {
  const rootSpan = newSpanId();

  function write(level, phase, spanId, parentSpanId, attrs = {}) {
    const safe = redactDeep(attrs);
    const entry = {
      ts: new Date().toISOString(),
      level,
      service,
      phase,
      trace_id: traceId,
      span_id: spanId,
      parent_span_id: parentSpanId,
      case_id: caseId,
    };
    for (const [k, v] of Object.entries(safe)) {
      if (!RESERVED.has(k)) entry[k] = v;
    }
    const line = JSON.stringify(entry);
    if (echo) {
      if (level === "error") console.error(line);
      else console.log(line);
    }
    if (auditPath) {
      try {
        mkdirSync(dirname(auditPath), { recursive: true });
        appendFileSync(auditPath, line + "\n");
      } catch {
        /* auditoria é best-effort: falha de disco não derruba o caso */
      }
    }
    return entry;
  }

  return {
    traceId,
    rootSpan,
    info: (phase, attrs, parent = null) => write("info", phase, newSpanId(), parent ?? rootSpan, attrs),
    warn: (phase, attrs, parent = null) => write("warn", phase, newSpanId(), parent ?? rootSpan, attrs),
    error: (phase, attrs, parent = null) => write("error", phase, newSpanId(), parent ?? rootSpan, attrs),
    /**
     * Abre um span (fase ou chamada de tool). end(status, attrs) emite uma linha com durationMs.
     * @param {string} phase
     * @param {object} [attrs]
     * @param {string|null} [parent] span pai (default: span raiz do caso)
     */
    span(phase, attrs = {}, parent = null) {
      const spanId = newSpanId();
      const parentId = parent ?? rootSpan;
      const t0 = Date.now();
      return {
        spanId,
        end(status = "ok", extra = {}) {
          const level = status === "error" ? "error" : "info";
          return write(level, phase, spanId, parentId, {
            ...attrs,
            ...extra,
            status,
            durationMs: Date.now() - t0,
          });
        },
      };
    },
  };
}
