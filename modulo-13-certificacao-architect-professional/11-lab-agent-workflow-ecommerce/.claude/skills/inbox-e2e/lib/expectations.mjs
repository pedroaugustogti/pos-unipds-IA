import { readFile } from "node:fs/promises";
import { join, dirname } from "node:path";
import { fileURLToPath } from "node:url";

const skillRoot = join(dirname(fileURLToPath(import.meta.url)), "..");
const labRoot = join(skillRoot, "../../..");

export async function loadE2eConfig() {
  const cfg = JSON.parse(
    await readFile(join(labRoot, "config", "test", "e2e.json"), "utf8"),
  );
  return { labRoot, skillRoot, cfg };
}

export async function loadFixture(skillRoot, name, runId) {
  const raw = await readFile(join(skillRoot, "fixtures", name), "utf8");
  return raw.replaceAll("{{RUN_ID}}", runId).trim();
}

export function matchTool(toolsCalled, expectedAny) {
  const normalized = (toolsCalled || []).map((t) =>
    String(t).replace(/^mcp__ecommerce__/, ""),
  );
  return (expectedAny || []).some((e) => normalized.includes(e));
}
