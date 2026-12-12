/**
 * Poll producer loop
 * Usage: node apps/inbox-pipeline/src/cli/poll.mjs [--fs]
 */
import { spawn } from "node:child_process";
import { fileURLToPath } from "node:url";
import { dirname, join } from "node:path";
import { loadPipelineConfig } from "../config/load-config.mjs";

const here = dirname(fileURLToPath(import.meta.url));
const syncScript = join(here, "sync.mjs");

async function runOnce(extraArgs) {
  return new Promise((resolve, reject) => {
    const child = spawn(process.execPath, [syncScript, ...extraArgs], {
      stdio: "inherit",
    });
    child.on("exit", (code) =>
      code === 0 ? resolve() : reject(new Error(`sync exit ${code}`)),
    );
  });
}

async function main() {
  const extraArgs = process.argv.slice(2);
  const { inboxPoll } = await loadPipelineConfig();
  const seconds = Number(inboxPoll.poll?.intervalSeconds ?? 60);
  const acceptTo = inboxPoll.email?.acceptTo ?? "?";

  console.error(`[poll] watching ${acceptTo} every ${seconds}s (Ctrl+C to stop)`);

  const tick = async () => {
    try {
      await runOnce(extraArgs);
    } catch (err) {
      console.error("[poll] error:", err.message || err);
    }
  };

  await tick();
  setInterval(tick, seconds * 1000);
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
