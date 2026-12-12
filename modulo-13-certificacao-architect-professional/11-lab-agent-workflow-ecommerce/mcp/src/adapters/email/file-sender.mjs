/**
 * Outbox local (lab) — grava MIME/JSON quando envio live indisponível.
 */
import { mkdir, writeFile } from "node:fs/promises";
import { join } from "node:path";

/**
 * @param {{
 *   outboxDir: string,
 *   from: string,
 *   fromName?: string,
 *   to: string,
 *   subject: string,
 *   text: string,
 *   html?: string,
 *   replyTo?: string,
 *   headers?: Record<string, string>,
 *   reason?: string,
 * }} opts
 */
export async function sendViaFile(opts) {
  await mkdir(opts.outboxDir, { recursive: true });
  const id = `out-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
  const fromHeader = opts.fromName
    ? `${opts.fromName} <${opts.from}>`
    : opts.from;
  const headers = {
    From: fromHeader,
    To: opts.to,
    Subject: opts.subject,
    Date: new Date().toUTCString(),
    "Message-ID": `<${id}@lab.local>`,
    "MIME-Version": "1.0",
    "Content-Type": 'text/plain; charset="UTF-8"',
    ...(opts.replyTo ? { "Reply-To": opts.replyTo } : {}),
    ...(opts.headers || {}),
  };

  const eml =
    Object.entries(headers)
      .map(([k, v]) => `${k}: ${v}`)
      .join("\r\n") +
    "\r\n\r\n" +
    opts.text;

  const meta = {
    id,
    provider: "file",
    reason: opts.reason || null,
    from: opts.from,
    fromName: opts.fromName || null,
    to: opts.to,
    subject: opts.subject,
    replyTo: opts.replyTo || null,
    created_at: new Date().toISOString(),
  };

  const emlPath = join(opts.outboxDir, `${id}.eml`);
  const metaPath = join(opts.outboxDir, `${id}.json`);
  await writeFile(emlPath, eml, "utf8");
  await writeFile(metaPath, JSON.stringify(meta, null, 2), "utf8");

  return {
    provider: "file",
    message_id: headers["Message-ID"],
    outbox_id: id,
    eml_path: emlPath,
    meta_path: metaPath,
    delivered: [],
    queued: [opts.to],
  };
}
