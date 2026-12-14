/**
 * Helpers para e-mail inbound (reply-only policy).
 */

/**
 * Garante Message-ID com ângulos RFC 5322 (`<id@host>`).
 * @param {string|null|undefined} id
 * @returns {string|null}
 */
export function normalizeMessageId(id) {
  const raw = String(id || "").trim().replace(/\s+/g, "");
  if (!raw) return null;
  if (raw.startsWith("<") && raw.endsWith(">")) return raw;
  return `<${raw.replace(/^<|>$/g, "")}>`;
}

/**
 * @param {string|null|undefined} raw
 * @returns {string|null}
 */
export function extractMessageId(raw) {
  const s = String(raw || "");
  const m =
    s.match(/^Message-ID:\s*(.+)$/im) || s.match(/^Message-Id:\s*(.+)$/im);
  if (!m?.[1]) return null;
  return normalizeMessageId(m[1]);
}

/**
 * Extrai cadeia References do inbound (se houver).
 * @param {string|null|undefined} raw
 * @returns {string[]}
 */
function extractReferences(raw) {
  const m = String(raw || "").match(/^References:\s*(.+)$/im);
  if (!m?.[1]) return [];
  const ids = m[1].match(/<[^>]+>/g) || [];
  return ids.map((id) => normalizeMessageId(id)).filter(Boolean);
}

/**
 * References para reply: refs existentes + Message-ID do inbound.
 * @param {string|null|undefined} inboundRaw
 * @param {string|null|undefined} inboundMsgId
 * @returns {string|null}
 */
export function buildReplyReferences(inboundRaw, inboundMsgId) {
  const mid = normalizeMessageId(inboundMsgId || extractMessageId(inboundRaw));
  const refs = extractReferences(inboundRaw);
  const ordered = [];
  for (const id of [...refs, mid]) {
    if (id && !ordered.includes(id)) ordered.push(id);
  }
  return ordered.length ? ordered.join(" ") : null;
}

/**
 * @param {string|null|undefined} raw
 * @returns {string|null}
 */
export function extractSubject(raw) {
  const m = String(raw || "").match(/^Subject:\s*(.+)$/im);
  return m?.[1]?.trim() || null;
}

/**
 * Assunto base sem prefixos Re:/Fwd: (Thread-Topic / matching).
 * @param {string|null|undefined} subject
 */
export function stripReplyPrefixes(subject) {
  return String(subject || "")
    .trim()
    .replace(/^(?:(?:re|fw|fwd)\s*:\s*)+/i, "")
    .trim();
}

/**
 * @param {string|null|undefined} raw
 * @returns {string|null}
 */
export function extractFromAddress(raw) {
  const s = String(raw || "");
  const angle = s.match(/From:\s*[^<\n]*<([^>\s]+@[^>\s]+)>/i);
  if (angle?.[1]) return angle[1].toLowerCase();
  const bare = s.match(/From:\s*([^\s<]+@[^\s>]+)/i);
  return bare?.[1]?.toLowerCase() || null;
}

/**
 * Inbound sintético (inject KV/local) — NÃO é e-mail real do cliente.
 * @param {string|null|undefined} raw
 */
export function isSyntheticInbound(raw) {
  const s = String(raw || "");
  if (/@lab\.local>?/i.test(s) && /E2E[_-]?(RUN|DELAY)/i.test(s)) return true;
  if (/e2edelay/i.test(s) && !/^Received:/im.test(s)) return true;
  if (/X-Lab-Synthetic:\s*true/i.test(s)) return true;
  return false;
}

/**
 * Parece ter passado por roteamento real (Gmail → CF Email Routing).
 * @param {string|null|undefined} raw
 */
export function isLiveInbound(raw) {
  const s = String(raw || "");
  if (isSyntheticInbound(s)) return false;
  if (/^Received:/im.test(s)) return true;
  if (/DKIM-Signature:/i.test(s) && /@gmail\.com/i.test(s)) return true;
  if (/cloudflare|cf\.email|email\.cloudflare/i.test(s)) return true;
  return false;
}

/**
 * Assunto de reply: SEMPRE preserva o subject do inbound (histórico/thread).
 * Template subject só entra se não houver subject original.
 * @param {string|null|undefined} originalSubject
 * @param {string|null|undefined} proposed
 */
export function replySubject(originalSubject, proposed) {
  const orig = String(originalSubject || "").trim();
  if (orig) {
    return /^re\s*:/i.test(orig) ? orig : `Re: ${orig}`;
  }
  const prop = String(proposed || "").trim();
  if (prop) {
    return /^re\s*:/i.test(prop) ? prop : `Re: ${prop}`;
  }
  return "Re: seu contato";
}
