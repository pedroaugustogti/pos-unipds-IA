/**
 * Utilitários compartilhados pelos hooks da CLI (.claude/hooks/*.mjs).
 * Mesmo contrato que os antigos hooks Python: payload JSON no stdin, exit 2 bloqueia.
 */
import { appendFileSync, mkdirSync } from "node:fs";
import { dirname, isAbsolute, relative, resolve, sep } from "node:path";

/** Lê o stdin inteiro. `ok` é false quando não é JSON válido (cada hook decide o que fazer). */
export async function readPayload() {
  let raw = "";
  for await (const chunk of process.stdin) raw += chunk;
  try {
    const parsed = JSON.parse(raw);
    return { ok: true, payload: isObject(parsed) ? parsed : {} };
  } catch {
    return { ok: false, payload: {} };
  }
}

/** Raiz do projeto: CLAUDE_PROJECT_DIR, ou o cwd quando a variável não existe. */
export function projectRoot() {
  return process.env.CLAUDE_PROJECT_DIR || process.cwd();
}

/** Mesma precedência do hook Python: tool_input, depois input, depois objeto vazio. */
export function toolInputOf(payload) {
  const value = payload.tool_input || payload.input || {};
  return isObject(value) ? value : {};
}

/** Acrescenta uma linha JSON em `path`, criando o diretório se preciso. */
export function appendJsonl(path, row) {
  mkdirSync(dirname(path), { recursive: true });
  appendFileSync(path, JSON.stringify(row) + "\n", "utf8");
}

/** Escreve o motivo em stderr (a CLI devolve ao Claude) e retorna o exit code de bloqueio. */
export function block(message) {
  process.stderr.write(message.endsWith("\n") ? message : message + "\n");
  return 2;
}

export function isObject(value) {
  return value !== null && typeof value === "object" && !Array.isArray(value);
}

/** Caminho relativo POSIX dentro da raiz, ou null se estiver fora dela (ou for a própria raiz). */
export function relativeInside(root, rawPath) {
  const rel = relative(root, resolve(root, rawPath));
  if (!rel || rel === ".." || rel.startsWith(".." + sep) || isAbsolute(rel)) return null;
  return rel.split(sep).join("/");
}
