/**
 * Helpers para e-mail inbound (reply-only policy).
 */

/**
 * @param {string|null|undefined} raw
 * @returns {string|null}
 */
export function extractMessageId(raw) {
  const s = String(raw || "");
  const m =
    s.match(/^Message-ID:\s*(.+)$/im) || s.match(/^Message-Id:\s*(.+)$/im);
  if (!m?.[1]) return null;
  return m[1].trim().replace(/\s+/g, "");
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
 * Assunto de reply a partir do original.
 * @param {string|null|undefined} originalSubject
 * @param {string|null|undefined} proposed
 */
export function replySubject(originalSubject, proposed) {
  const orig = String(originalSubject || "").trim();
  const prop = String(proposed || "").trim();
  if (prop && /^re\s*:/i.test(prop)) return prop;
  if (orig) {
    return /^re\s*:/i.test(orig) ? orig : `Re: ${orig}`;
  }
  return prop || "Re: seu contato";
}
