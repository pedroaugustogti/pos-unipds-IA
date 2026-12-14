import { mkdirSync, writeFileSync } from "node:fs";
import { resolve } from "node:path";

/**
 * @param {string} auditDir
 */
export function createAuditor(auditDir) {
  return function audit(event) {
    mkdirSync(auditDir, { recursive: true });
    const line =
      JSON.stringify({ ...event, ts: new Date().toISOString() }) + "\n";
    writeFileSync(resolve(auditDir, "mcp-tools.jsonl"), line, { flag: "a" });
  };
}
