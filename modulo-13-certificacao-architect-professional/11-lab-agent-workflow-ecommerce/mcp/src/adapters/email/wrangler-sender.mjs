/**
 * Envio via `wrangler email sending send` (OAuth local do Wrangler).
 *
 * Gaps corrigidos:
 * - Windows shell:true + --text multilinha cortava no 1º \n (Gmail via só "Olá Pedro,")
 * - spawn npx.cmd shell:false → ENOENT/EINVAL no Windows
 *
 * Estratégia: gera .ps1 temp que lê body via Get-Content -Raw e chama npx wrangler.
 */
import { spawn } from "node:child_process";
import { writeFile, mkdtemp, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";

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
  const tmp = await mkdtemp(join(tmpdir(), "wrangler-mail-"));
  const textPath = join(tmp, "body.txt");
  const scriptPath = join(tmp, "send.ps1");
  await writeFile(textPath, opts.text, "utf8");

  let htmlPath = null;
  if (opts.html) {
    htmlPath = join(tmp, "body.html");
    await writeFile(htmlPath, opts.html, "utf8");
  }

  const ps = buildPs1({
    textPath,
    htmlPath,
    from: opts.from,
    fromName: opts.fromName,
    to: opts.to,
    subject: opts.subject,
    replyTo: opts.replyTo,
    headers: opts.headers || {},
  });
  await writeFile(scriptPath, ps, "utf8");

  const env = { ...process.env };
  delete env.CLOUDFLARE_API_TOKEN;

  try {
    const result = await spawnPsFile(scriptPath, {
      cwd: opts.cwd || process.cwd(),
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
      raw: { stdout: result.stdout.trim(), stderr: result.stderr.trim() },
    };
  } finally {
    await rm(tmp, { recursive: true, force: true }).catch(() => undefined);
  }
}

/**
 * @param {{
 *   textPath: string,
 *   htmlPath: string|null,
 *   from: string,
 *   fromName?: string,
 *   to: string,
 *   subject: string,
 *   replyTo?: string,
 *   headers: Record<string, string>,
 * }} p
 */
function buildPs1(p) {
  const lit = (s) => `'${String(s).replace(/'/g, "''")}'`;
  const lines = [
    "$ErrorActionPreference = 'Stop'",
    `$text = Get-Content -Raw -Encoding utf8 -LiteralPath ${lit(p.textPath)}`,
    "$argsList = @(",
    "  '--yes','wrangler','email','sending','send',",
    `  '--from', ${lit(p.from)},`,
    `  '--to', ${lit(p.to)},`,
    `  '--subject', ${lit(p.subject)},`,
    "  '--text', $text",
    ")",
  ];
  if (p.fromName) {
    lines.push(`$argsList += @('--from-name', ${lit(p.fromName)})`);
  }
  if (p.replyTo) {
    lines.push(`$argsList += @('--reply-to', ${lit(p.replyTo)})`);
  }
  if (p.htmlPath) {
    lines.push(
      `$html = Get-Content -Raw -Encoding utf8 -LiteralPath ${lit(p.htmlPath)}`,
    );
    lines.push(`$argsList += @('--html', $html)`);
  }
  for (const [k, v] of Object.entries(p.headers)) {
    if (v == null || v === "") continue;
    lines.push(`$argsList += @('--header', ${lit(`${k}:${v}`)})`);
  }
  lines.push("npx @argsList");
  lines.push("exit $LASTEXITCODE");
  return lines.join("\n");
}

/**
 * @param {string} scriptPath
 * @param {{ cwd: string, env: NodeJS.ProcessEnv, timeoutMs: number }} opts
 */
function spawnPsFile(scriptPath, { cwd, env, timeoutMs }) {
  return new Promise((resolvePromise, reject) => {
    const child = spawn(
      "powershell.exe",
      ["-NoProfile", "-NonInteractive", "-File", scriptPath],
      {
        cwd,
        env,
        shell: false,
        windowsHide: true,
        stdio: ["ignore", "pipe", "pipe"],
      },
    );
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
