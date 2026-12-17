/**
 * Garante que os hooks da CLI (.claude/settings.json) realmente disparam.
 *
 * - Cada comando segue o formato `node "$CLAUDE_PROJECT_DIR/.claude/hooks/x.mjs"` (sem python, sem caminho absoluto).
 * - Todo .mjs em .claude/hooks/ está ligado em settings.json.
 * - Cada comando é executado pelo shell com um payload de probe e tem o exit code esperado.
 *   Falha se o comando não existir (ex.: "python: command not found", exit 127).
 * - sdk/src/run-case.ts carrega settingSources ["project"], ou seja, o runner lê estes mesmos hooks.
 *
 * Não move dinheiro: o probe de refund usa pedido fictício sem aprovação e só exercita o gate (exit 2).
 * Os hooks de auditoria (log_event, post_audit) acrescentam linhas de probe em data/audit/ (gitignored).
 */
import assert from "node:assert/strict";
import { readFileSync, readdirSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { spawnSync } from "node:child_process";

const REPO = resolve(dirname(fileURLToPath(import.meta.url)), "../../..");
const HOOKS_DIR = resolve(REPO, ".claude/hooks");
const TIMEOUT_MS = 60_000;
const COMMAND_RX = /^node "\$CLAUDE_PROJECT_DIR\/\.claude\/hooks\/([a-z_]+)\.mjs"$/;

// Payload de probe por script e exit code esperado.
const PROBES = {
  "block_dangerous.mjs": {
    payload: { tool_name: "Bash", tool_input: { command: "sudo ls" } },
    expect: 2,
  },
  "pre_refund_gate.mjs": {
    payload: {
      tool_name: "mcp__ecommerce__process_refund",
      tool_input: { order_id: "ORD-WIRING-PROBE", amount_cents: 25000, reason_id: "defect", currency: "BRL" },
    },
    expect: 2, // fail-closed: acima do limiar, sem aprovação, sem banco
  },
  "policy_parity.mjs": {
    payload: { tool_name: "Read", tool_input: { file_path: "README.md" } },
    expect: 0, // não é edição de policy/ ou config/
  },
  "sdk_typecheck.mjs": {
    payload: { tool_name: "Read", tool_input: { file_path: "README.md" } },
    expect: 0, // não é edição de sdk/*.ts
  },
  "log_event.mjs": {
    payload: { hook_event_name: "WiringProbe", tool_name: "mcp__ecommerce__probe" },
    expect: 0,
  },
  "post_audit.mjs": {
    payload: { tool_name: "mcp__ecommerce__probe", tool_input: {}, tool_response: {} },
    expect: 0,
  },
};

const settings = JSON.parse(readFileSync(resolve(REPO, ".claude/settings.json"), "utf8"));
const runnerSrc = readFileSync(resolve(REPO, "sdk/src/run-case.ts"), "utf8");

// 1. Lista de comandos configurados.
const entries = [];
for (const [event, groups] of Object.entries(settings.hooks ?? {})) {
  for (const group of groups) {
    for (const hook of group.hooks ?? []) {
      entries.push({ event, matcher: group.matcher, command: hook.command });
    }
  }
}
assert.ok(entries.length > 0, "settings.json sem hooks");

// 2. Formato: node + caminho relativo ao $CLAUDE_PROJECT_DIR, nada de python ou caminho absoluto.
const wired = new Set();
for (const e of entries) {
  const m = COMMAND_RX.exec(e.command);
  assert.ok(m, `comando fora do formato esperado: ${e.command}`);
  const script = `${m[1]}.mjs`;
  wired.add(script);
  assert.ok(readdirSync(HOOKS_DIR).includes(script), `arquivo do hook não existe: ${script}`);
  assert.ok(PROBES[script], `hook sem probe no teste: ${script}`);
}

// 3. Todo hook .mjs do diretório está ligado no settings.json.
for (const file of readdirSync(HOOKS_DIR).filter((f) => f.endsWith(".mjs"))) {
  assert.ok(wired.has(file), `hook sem ligação em settings.json: ${file}`);
}

// 4. Cada comando dispara de verdade, pelo shell, com o exit code esperado.
for (const e of entries) {
  const script = COMMAND_RX.exec(e.command)[1] + ".mjs";
  const { payload, expect } = PROBES[script];
  // O shell do runner expande $CLAUDE_PROJECT_DIR; aqui substituímos pela raiz do repo.
  const cmd = e.command.split("$CLAUDE_PROJECT_DIR").join(REPO);
  const r = spawnSync(cmd, {
    shell: true,
    cwd: REPO,
    encoding: "utf8",
    input: JSON.stringify(payload),
    timeout: TIMEOUT_MS,
    env: { ...process.env, CLAUDE_PROJECT_DIR: REPO },
  });
  assert.equal(
    r.status,
    expect,
    `${e.event}/${e.matcher} ${script}: exit ${r.status}, esperado ${expect}. stderr: ${r.stderr || r.error?.message || "(vazio)"}`,
  );
}

// 5. O runner do SDK carrega as configurações do projeto (inclui estes hooks).
assert.match(
  runnerSrc,
  /settingSources:\s*\["project"\]/,
  "sdk/src/run-case.ts deve carregar settingSources ['project'] para o runner ler os hooks da CLI",
);

// 6. Gate de refund continua ligado a process_refund em PreToolUse.
assert.ok(
  settings.hooks.PreToolUse.some(
    (g) => g.matcher === "mcp__ecommerce__process_refund" && g.hooks.some((h) => h.command.includes("pre_refund_gate.mjs")),
  ),
  "pre_refund_gate.mjs deve estar ligado a mcp__ecommerce__process_refund em PreToolUse",
);

console.log(`cli-hooks-wiring.test.mjs ok (${entries.length} comandos disparados, runner com settingSources project)`);
