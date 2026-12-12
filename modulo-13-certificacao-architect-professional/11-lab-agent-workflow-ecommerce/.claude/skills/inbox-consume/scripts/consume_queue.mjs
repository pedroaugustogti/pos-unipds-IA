/**
 * Thin skill entry → apps/inbox-pipeline consumer
 */
import { spawn } from "node:child_process";
import { fileURLToPath } from "node:url";
import { dirname, join } from "node:path";

const labRoot = join(dirname(fileURLToPath(import.meta.url)), "../../../..");
const cli = join(labRoot, "apps/inbox-pipeline/src/cli/consume.mjs");

const child = spawn(process.execPath, [cli], {
  cwd: labRoot,
  stdio: "inherit",
});
child.on("exit", (code) => process.exit(code ?? 1));
