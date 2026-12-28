#!/usr/bin/env node
/**
 * PreToolUse Bash (lab 13, Java/Spring AI). Exit 2 bloqueia a chamada.
 * Casa por regex com limite de palavra, não por substring. Payload inválido → permite.
 * Regras equivalentes ao hook TS (lab 11), com os comandos de aprovação do CLI Java.
 */
import { block, readPayload, toolInputOf } from "./lib/hook-io.mjs";

// Cada regra: [regex, motivo]. Aplicadas ao comando em minúsculas.
const DENY_RULES = [
  [/\bgit\s+push\b.*\s(--force|-f)(\s|$|-)/, "git push forçado"],
  [/\bgit\s+push\b.*--force-with-lease/, "git push forçado"],
  [/\brm\s+(-[a-z]*r[a-z]*f|-[a-z]*f[a-z]*r|--recursive\s+--force|--force\s+--recursive)\b/, "rm recursivo forçado"],
  [/\bsudo\b/, "sudo"],
  [/\b(curl|wget)\b[^|;&]*\|\s*(ba|z|da)?sh\b/, "download para shell"],
  [/\|\s*(ba|z|da)?sh\b/, "pipe para shell"],
  [/\bmkfs(\.\w+)?\b/, "formatação de disco"],
  [/\bdd\s+if=.*\bof=\/dev\//, "escrita direta em dispositivo"],
  [/>\s*data\/approvals\//, "escrita em data/approvals via shell"],
  [/\bcp\b.*\bdata\/approvals\//, "cópia para data/approvals via shell"],
  [/--refund-gate-approve\b/, "aprovação HITL deve ser feita por humano, fora do agente"],
];

async function main() {
  const { ok, payload } = await readPayload();
  if (!ok) return 0;
  const command = String(toolInputOf(payload).command ?? "").toLowerCase();
  for (const [rx, reason] of DENY_RULES) {
    if (rx.test(command)) return block(`blocked by PreToolUse: ${reason}`);
  }
  return 0;
}

process.exitCode = await main();
