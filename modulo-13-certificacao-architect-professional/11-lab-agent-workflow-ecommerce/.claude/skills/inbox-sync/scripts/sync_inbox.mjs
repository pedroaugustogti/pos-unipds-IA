/**
 * Thin skill entry → apps/inbox-pipeline producer
 * Usage: npm run inbox:sync [-- --fs]
 */
import { spawn } from "node:child_process";
import { fileURLToPath } from "node:url";
import { dirname, join } from "node:path";

const labRoot = join(dirname(fileURLToPath(import.meta.url)), "../../../..");
const cli = join(labRoot, "apps/inbox-pipeline/src/cli/sync.mjs");
const args = process.argv.slice(2);

const child = spawn(process.execPath, [cli, ...args], {
  cwd: labRoot,
  stdio: "inherit",
});
child.on("exit", (code) => process.exit(code ?? 1));
