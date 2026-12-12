/**
 * Envio via `wrangler email sending send` (OAuth local do Wrangler).
 * Não usa CLOUDFLARE_API_TOKEN — remove do env do processo filho.
 */
import { spawn } from "node:child_process";

function q(v) {
  // PowerShell/cmd-safe single-arg quoting
  return `"${String(v).replace(/"/g, '\\"')}"`;
}

/**
 * @param {{
 *   from: string,
 *   fromName?: string,
 *   to: string,
 *   subject: string,
 *   text: string,
 *   html?: string,
 *   replyTo?: string,
 *   cwd?: string,
 * }} opts
 */
export async function sendViaWrangler(opts) {
  const parts = [
    "npx",
    "--yes",
    "wrangler",
    "email",
    "sending",
    "send",
    "--from",
    q(opts.from),
    "--to",
    q(opts.to),
    "--subject",
    q(opts.subject),
    "--text",
    q(opts.text),
  ];
  if (opts.fromName) parts.push("--from-name", q(opts.fromName));
  if (opts.replyTo) parts.push("--reply-to", q(opts.replyTo));
  if (opts.html) parts.push("--html", q(opts.html));

  const command = parts.join(" ");
  const env = { ...process.env };
  delete env.CLOUDFLARE_API_TOKEN;

  const result = await new Promise((resolvePromise, reject) => {
    const child = spawn(command, {
      cwd: opts.cwd || process.cwd(),
      env,
      shell: true,
      windowsHide: true,
    });
    let stdout = "";
    let stderr = "";
    child.stdout?.setEncoding("utf8");
    child.stderr?.setEncoding("utf8");
    child.stdout?.on("data", (c) => {
      stdout += c;
    });
    child.stderr?.on("data", (c) => {
      stderr += c;
    });
    child.on("error", reject);
    child.on("close", (code) => {
      resolvePromise({ code, stdout, stderr });
    });
  });

  const out = `${result.stdout}\n${result.stderr}`;
  if (result.code !== 0) {
    const err = new Error(
      out.trim().slice(0, 500) || `wrangler exit ${result.code}`,
    );
    err.code = "WRANGLER_SEND_FAILED";
    throw err;
  }

  const delivered = [];
  const m = out.match(/Delivered to:\s*(.+)/i);
  if (m) delivered.push(m[1].trim());

  return {
    provider: "wrangler",
    message_id: null,
    delivered: delivered.length ? delivered : [opts.to],
    queued: [],
    permanent_bounces: [],
    suppressed_recipients: [],
    raw: { stdout: result.stdout.trim(), stderr: result.stderr.trim() },
  };
}
