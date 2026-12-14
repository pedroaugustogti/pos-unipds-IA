/**
 * Envio via Wrangler Email Sending (OAuth local).
 *
 * Windows: NÃO usar npx.cmd/PowerShell para --text/--html — cmd.exe
 * corta multilinha e HTML (`<`, `&`, …). Gmail recebia só o <title>.
 *
 * Estratégia: node <wrangler.js> com argv (CreateProcessW, sem shell).
 */
import { spawn } from "node:child_process";
import { access, mkdtemp, rm, writeFile } from "node:fs/promises";
import { createRequire } from "node:module";
import { tmpdir } from "node:os";
import { dirname, join } from "node:path";

const require = createRequire(import.meta.url);

/**
 * @param {string} cwd
 */
async function resolveWranglerEntry(cwd) {
  const candidates = [];
  try {
    const pkg = require.resolve("wrangler/package.json", { paths: [cwd] });
    candidates.push(join(dirname(pkg), "bin", "wrangler.js"));
    candidates.push(join(dirname(pkg), "wrangler-dist", "cli.js"));
  } catch {
    /* not in cwd node_modules */
  }
  candidates.push(join(cwd, "node_modules", "wrangler", "bin", "wrangler.js"));
  candidates.push(
    join(cwd, "node_modules", "wrangler", "wrangler-dist", "cli.js"),
  );

  for (const p of candidates) {
    try {
      await access(p);
      return p;
    } catch {
      /* next */
    }
  }
  throw new Error(
    `wrangler CLI não encontrado em ${cwd}. Rode: npm install --prefix workers/email-ingress`,
  );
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
 *   headers?: Record<string, string>,
 *   cwd?: string,
 * }} opts
 */
export async function sendViaWrangler(opts) {
  const cwd = opts.cwd || process.cwd();
  const wranglerJs = await resolveWranglerEntry(cwd);

  const args = [
    wranglerJs,
    "email",
    "sending",
    "send",
    "--from",
    opts.from,
    "--to",
    opts.to,
    "--subject",
    opts.subject,
    "--text",
    opts.text,
  ];
  if (opts.fromName) args.push("--from-name", opts.fromName);
  if (opts.replyTo) args.push("--reply-to", opts.replyTo);
  if (opts.html) args.push("--html", opts.html);
  for (const [k, v] of Object.entries(opts.headers || {})) {
    if (v == null || v === "") continue;
    args.push("--header", `${k}:${v}`);
  }

  const env = { ...process.env };
  delete env.CLOUDFLARE_API_TOKEN;

  // Debug dump (sem token): útil se Gmail voltar truncado
  const tmp = await mkdtemp(join(tmpdir(), "wrangler-mail-"));
  try {
    await writeFile(join(tmp, "body.txt"), opts.text, "utf8");
    if (opts.html) await writeFile(join(tmp, "body.html"), opts.html, "utf8");

    const result = await spawnNode(args, {
      cwd,
      env,
      timeoutMs: 120_000,
    });

    const out = `${result.stdout}\n${result.stderr}`;
    if (result.code !== 0) {
      const err = new Error(
        out.trim().slice(0, 800) || `wrangler exit ${result.code}`,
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
      raw: {
        stdout: result.stdout.trim(),
        stderr: result.stderr.trim(),
        wrangler: wranglerJs,
        text_bytes: Buffer.byteLength(opts.text, "utf8"),
        html_bytes: opts.html ? Buffer.byteLength(opts.html, "utf8") : 0,
      },
    };
  } finally {
    await rm(tmp, { recursive: true, force: true }).catch(() => undefined);
  }
}

/**
 * @param {string[]} args node argv (first = script)
 * @param {{ cwd: string, env: NodeJS.ProcessEnv, timeoutMs: number }} opts
 */
function spawnNode(args, { cwd, env, timeoutMs }) {
  return new Promise((resolvePromise, reject) => {
    const child = spawn(process.execPath, args, {
      cwd,
      env,
      shell: false,
      windowsHide: true,
      stdio: ["ignore", "pipe", "pipe"],
    });
    let stdout = "";
    let stderr = "";
    const timer = setTimeout(() => {
      child.kill();
      reject(new Error(`wrangler send timed out after ${timeoutMs}ms`));
    }, timeoutMs);
    child.stdout?.setEncoding("utf8");
    child.stderr?.setEncoding("utf8");
    child.stdout?.on("data", (c) => {
      stdout += c;
    });
    child.stderr?.on("data", (c) => {
      stderr += c;
    });
    child.on("error", (err) => {
      clearTimeout(timer);
      reject(err);
    });
    child.on("close", (code) => {
      clearTimeout(timer);
      resolvePromise({ code, stdout, stderr });
    });
  });
}

export { resolveWranglerEntry };
