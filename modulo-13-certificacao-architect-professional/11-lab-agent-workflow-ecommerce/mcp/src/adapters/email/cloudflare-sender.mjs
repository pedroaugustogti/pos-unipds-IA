/**
 * Cloudflare Email Sending REST API.
 * POST /accounts/{account_id}/email/sending/send
 */

/**
 * @param {{
 *   apiBaseUrl: string,
 *   accountId: string,
 *   token: string,
 *   from: string,
 *   fromName?: string,
 *   to: string,
 *   subject: string,
 *   text: string,
 *   html?: string,
 *   replyTo?: string,
 *   headers?: Record<string, string>,
 * }} opts
 */
export async function sendViaCloudflare(opts) {
  const from =
    opts.fromName && opts.fromName.trim()
      ? { address: opts.from, name: opts.fromName }
      : opts.from;

  const body = {
    to: opts.to,
    from,
    subject: opts.subject,
    text: opts.text,
  };
  if (opts.html) body.html = opts.html;
  if (opts.replyTo) body.reply_to = opts.replyTo;
  if (opts.headers && Object.keys(opts.headers).length) {
    body.headers = opts.headers;
  }

  const url = `${opts.apiBaseUrl.replace(/\/$/, "")}/accounts/${opts.accountId}/email/sending/send`;
  const res = await fetch(url, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${opts.token}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify(body),
  });

  const json = await res.json().catch(() => null);
  if (!res.ok || json?.success === false) {
    const errMsg =
      json?.errors?.map((e) => e.message || e.code).join("; ") ||
      `HTTP ${res.status}`;
    const err = new Error(errMsg);
    err.status = res.status;
    err.code = json?.errors?.[0]?.code;
    err.payload = json;
    throw err;
  }

  return {
    provider: "cloudflare",
    message_id: json.result?.message_id || null,
    delivered: json.result?.delivered || [],
    queued: json.result?.queued || [],
    permanent_bounces: json.result?.permanent_bounces || [],
    suppressed_recipients: json.result?.suppressed_recipients || [],
    raw: json.result || null,
  };
}
