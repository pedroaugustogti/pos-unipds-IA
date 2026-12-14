/**
 * Gate: solicitante (From do inbound) deve ser o customer_email do pedido.
 * Evita IDOR de atendimento (pedido de outro cliente).
 */

/**
 * @param {unknown} email
 */
export function normalizeEmail(email) {
  return String(email ?? "")
    .trim()
    .toLowerCase();
}

/**
 * @param {{ customer_email?: string|null }|null|undefined} order
 * @param {unknown} claimantEmail From do e-mail inbound / brief.ids.fromEmail
 * @returns {{ ok: true } | { ok: false, error: string, code: string }}
 */
export function assertOrderClaimant(order, claimantEmail) {
  const claim = normalizeEmail(claimantEmail);
  if (!claim) {
    return {
      ok: false,
      code: "claimant_required",
      error:
        "claimant_email obrigatório — use o From do inbound (brief.ids.fromEmail)",
    };
  }

  const owner = normalizeEmail(order?.customer_email);
  if (!owner) {
    return {
      ok: false,
      code: "order_email_missing",
      error: "pedido sem customer_email — ownership não verificável",
    };
  }

  if (claim !== owner) {
    return {
      ok: false,
      code: "ownership_mismatch",
      error:
        "ownership_mismatch: o e-mail do solicitante não corresponde ao titular do pedido",
    };
  }

  return { ok: true };
}
