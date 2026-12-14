/**
 * Idempotência de envio em ecommerce_inbox.email_send_idempotency.
 */
/**
 * @param {import('pg').Pool} pool
 * @param {string} key
 */
export async function loadSendIdempotency(pool, key) {
  const { rows } = await pool.query(
    `SELECT result FROM email_send_idempotency
     WHERE idempotency_key = $1
     LIMIT 1`,
    [String(key)],
  );
  return rows[0]?.result || null;
}

/**
 * @param {import('pg').Pool} pool
 * @param {string} key
 * @param {object} result
 */
export async function saveSendIdempotency(pool, key, result) {
  const status = String(result?.status || "sent");
  const template =
    result?.template != null ? String(result.template) : null;
  const orderRef =
    result?.order_ref != null
      ? String(result.order_ref)
      : extractOrderRef(key, result);

  await pool.query(
    `INSERT INTO email_send_idempotency
       (idempotency_key, status, template, order_ref, result, updated_at)
     VALUES ($1, $2, $3, $4, $5::jsonb, now())
     ON CONFLICT (idempotency_key) DO UPDATE SET
       status = EXCLUDED.status,
       template = EXCLUDED.template,
       order_ref = EXCLUDED.order_ref,
       result = EXCLUDED.result,
       updated_at = now()`,
    [String(key), status, template, orderRef, JSON.stringify(result)],
  );
}

/**
 * @param {import('pg').Pool} pool
 * @param {string} key
 */
export async function deleteSendIdempotency(pool, key) {
  await pool.query(
    `DELETE FROM email_send_idempotency WHERE idempotency_key = $1`,
    [String(key)],
  );
}

/**
 * @param {string} key
 * @param {object} result
 */
function extractOrderRef(key, result) {
  const fromVars = result?.order_number || result?.order_ref;
  if (fromVars) return String(fromVars);
  const m = String(key).match(
    /(?:purchase|payment-identified|payment-refunded|shipment-\w+):([^:]+)/i,
  );
  return m ? m[1] : null;
}
