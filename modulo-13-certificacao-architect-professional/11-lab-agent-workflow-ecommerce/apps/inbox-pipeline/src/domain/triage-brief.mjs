import {
  classifyIntent,
  extractCustomerId,
  extractOrderId,
  extractReadableEmailText,
  preview,
  snippet,
} from "./classify.mjs";
import {
  extractFromAddress,
  extractMessageId,
  extractSubject,
  isLiveInbound,
  isSyntheticInbound,
} from "../../../../mcp/src/lib/email-inbound.mjs";

/**
 * @typedef {{ id: string, content: string, contentExtract?: string|null, status: string, queuedAt?: string|null, consumedAt?: string|null, createdAt: string }} EmailRow
 * @typedef {{ id: string, emailId: string, content: string, createdAt: string }} ReplyRow
 * @typedef {{ email: EmailRow, replies: ReplyRow[] }} EmailHistory
 */

/**
 * Foco = última reply; senão e-mail inicial.
 * Histórico = IDs + pontos curtos (sem bodies completos).
 * @param {EmailHistory} history
 */
export function buildTriageBrief(history) {
  const { email, replies } = history;
  const sorted = [...(replies || [])].sort(
    (a, b) => new Date(a.createdAt) - new Date(b.createdAt),
  );

  const lastReply = sorted.length ? sorted[sorted.length - 1] : null;
  const initialText =
    email.contentExtract || extractReadableEmailText(email.content);
  const focus = lastReply
    ? {
        kind: "reply",
        id: lastReply.id,
        preview: preview(extractReadableEmailText(lastReply.content)),
        createdAt: toIso(lastReply.createdAt),
      }
    : {
        kind: "initial",
        id: email.id,
        preview: preview(initialText),
        createdAt: toIso(email.createdAt),
      };

  const focusText = focus.preview;
  const orderId = extractOrderId(focusText) || extractOrderId(initialText);
  const customerId =
    extractCustomerId(focusText) || extractCustomerId(initialText);
  const fromEmail =
    extractFromAddress(email.content) ||
    extractFromAddress(initialText) ||
    extractFromAddress(focusText);
  const messageId = extractMessageId(email.content);
  const subject = extractSubject(email.content);
  const liveInbound = isLiveInbound(email.content);
  const syntheticInbound = isSyntheticInbound(email.content);

  /** @type {{ id: string, kind: string, at: string, snippet: string }[]} */
  const historyPoints = [
    {
      id: email.id,
      kind: "initial",
      at: toIso(email.createdAt),
      snippet: snippet(initialText),
    },
    ...sorted.map((r) => ({
      id: r.id,
      kind: "reply",
      at: toIso(r.createdAt),
      snippet: snippet(extractReadableEmailText(r.content)),
    })),
  ];

  return {
    emailId: email.id,
    focus,
    ids: {
      replyIds: sorted.map((r) => r.id),
      orderId,
      customerId,
      fromEmail,
      messageId,
      subject,
    },
    inbound: {
      live: liveInbound,
      synthetic: syntheticInbound,
      messageId,
      fromEmail,
      subject,
    },
    historyPoints,
    intent: classifyIntent(focusText),
    replyCount: sorted.length,
    status: email.status,
    queuedAt: email.queuedAt ? toIso(email.queuedAt) : null,
    consumedAt: email.consumedAt ? toIso(email.consumedAt) : null,
  };
}

function toIso(v) {
  if (!v) return null;
  if (v instanceof Date) return v.toISOString();
  return new Date(v).toISOString();
}
