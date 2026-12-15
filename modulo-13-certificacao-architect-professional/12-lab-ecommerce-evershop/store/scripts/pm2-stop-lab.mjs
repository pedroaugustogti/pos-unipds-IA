/**
 * Para lab-evershop no PM2 antes do build — evita ENOENT em query.graphql
 * (API devolve HTML e o checkout quebra no meio do rebuild).
 */
import { spawnSync } from "node:child_process";

const r = spawnSync("pm2", ["stop", "lab-evershop"], {
  encoding: "utf8",
  shell: true,
});
if (r.status === 0) {
  console.log("[pm2-stop-lab] lab-evershop stopped");
} else {
  // Sem PM2 / app ausente — ok em CI ou first build
  console.log("[pm2-stop-lab] skip:", (r.stderr || r.stdout || "").trim().slice(0, 120));
}
