#!/usr/bin/env node
/**
 * PreToolUse gate para mcp__ecommerce__process_refund (lab 13, Java/Spring AI).
 *
 * Não duplica a regra: chama o mesmo CLI Java do servidor (`--refund-gate-eval`), que usa
 * RefundPolicyService (policy/hitl-refund.json em agent-core). Limiar R$100 = auto_max_cents 10000.
 * Falha fechada: jar ausente, timeout, erro ou exit diferente de 0 bloqueia o refund (exit 2).
 * O hook não lê o banco, então refunded_before_cents = 0 (limite inferior). O servidor MCP
 * recalcula o saldo real e é a barreira final.
 *
 * Pré-requisito: jar do módulo app construído (ver CLAUDE.md, "Build"), ou ACME_LAB_APP_JAR apontando para ele.
 */
import { spawnSync } from "node:child_process";
import { existsSync, readdirSync } from "node:fs";
import { join, resolve } from "node:path";
import { block, projectRoot, readPayload, toolInputOf } from "./lib/hook-io.mjs";

const GATE_TIMEOUT_MS = 60_000; // JVM + contexto Spring: mais lento que o gate TS

/** Localiza o jar executável do módulo app (exclui o "original-*.jar" do repackage). */
function findAppJar(root) {
  if (process.env.ACME_LAB_APP_JAR) return process.env.ACME_LAB_APP_JAR;
  const dir = resolve(root, "app", "target");
  if (!existsSync(dir)) return null;
  const jar = readdirSync(dir).find((f) => /^lab-agent-workflow-app-.*\.jar$/.test(f) && !f.startsWith("original-"));
  return jar ? join(dir, jar) : null;
}

function javaBin() {
  return process.env.JAVA_HOME ? join(process.env.JAVA_HOME, "bin", "java") : "java";
}

async function main() {
  const { ok, payload } = await readPayload();
  if (!ok) return block("refund blocked: hook recebeu payload inválido");

  const root = projectRoot();
  const inp = toolInputOf(payload);
  const gateInput = {
    order_id: String(inp.order_id ?? ""),
    amount_cents: inp.amount_cents ?? null,
    reason_id: String(inp.reason_id ?? ""),
    currency: String(inp.currency ?? "BRL"),
  };

  const jar = findAppJar(root);
  if (!jar) {
    return block("refund blocked: jar do módulo app não encontrado; rode mvn-jdk25.cmd -q -pl app -am package -DskipTests");
  }

  // Sem shell: o JSON segue como um único argumento.
  const proc = spawnSync(javaBin(), ["-jar", jar, "--refund-gate-eval", JSON.stringify(gateInput)], {
    encoding: "utf8",
    timeout: GATE_TIMEOUT_MS,
    cwd: root,
  });

  if (proc.error) {
    return block(`refund blocked: gate indisponível (${proc.error.message})`);
  }
  if (proc.status === 2) {
    const detail = (proc.stdout || proc.stderr || "").trim();
    return block(`HITL required: ${detail}. Aprovação: humano roda o comando de /approve-refund fora do agente.`);
  }
  if (proc.status !== 0) {
    return block(`refund blocked: gate retornou exit ${proc.status} ${(proc.stderr || "").trim()}`);
  }
  return 0;
}

process.exitCode = await main();
