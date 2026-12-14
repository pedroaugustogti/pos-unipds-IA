/**
 * order_placed → e-mail purchase-confirmation (templates lab 11).
 * Dispara CLI do lab-agent-workflow-ecommerce (Wrangler / outbox).
 */
import { spawn } from "node:child_process";
import { existsSync } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { error, info } from "@evershop/evershop/lib/log";

const __dirname = path.dirname(fileURLToPath(import.meta.url));

function resolveLab11Root() {
  if (process.env.LAB11_ROOT && existsSync(process.env.LAB11_ROOT)) {
    return path.resolve(process.env.LAB11_ROOT);
  }
  // dist|src/subscribers/order_placed → modulo-13/11-lab-agent-workflow-ecommerce
  const candidate = path.resolve(
    __dirname,
    "../../../../../../../11-lab-agent-workflow-ecommerce",
  );
  if (existsSync(path.join(candidate, "config", "mcp.json"))) {
    return candidate;
  }
  throw new Error(
    `lab-email: lab 11 não encontrado em ${candidate}. Defina LAB11_ROOT.`,
  );
}

/**
 * @param {string} labRoot
 * @param {string} orderNumber
 */
function runSend(labRoot, orderNumber) {
  const script = path.join(
    labRoot,
    "mcp",
    "scripts",
    "send-purchase-from-order.mjs",
  );
  return new Promise((resolve, reject) => {
    const env = { ...process.env };
    // Evita herdar EMAIL_SEND_PROVIDER=file de shells de smoke do agente.
    if (!process.env.LAB_EMAIL_PROVIDER) {
      delete env.EMAIL_SEND_PROVIDER;
    } else {
      env.EMAIL_SEND_PROVIDER = process.env.LAB_EMAIL_PROVIDER;
    }
    const child = spawn(process.execPath, [script, String(orderNumber)], {
      cwd: labRoot,
      env,
      stdio: ["ignore", "pipe", "pipe"],
      windowsHide: true,
    });
    let stdout = "";
    let stderr = "";
    const timer = setTimeout(() => {
      child.kill();
      reject(new Error("lab-email: send-purchase timed out (120s)"));
    }, 120_000);
    child.stdout?.setEncoding("utf8");
    child.stderr?.setEncoding("utf8");
    child.stdout?.on("data", (c) => {
      stdout += c;
    });
    child.stderr?.on("data", (c) => {
      stderr += c;
    });
    child.on("error", (err) => {
      clearTimeout(timer);
      reject(err);
    });
    child.on("close", (code) => {
      clearTimeout(timer);
      if (code !== 0) {
        reject(
          new Error(
            `lab-email: send exit ${code}: ${(stderr || stdout).trim().slice(0, 600)}`,
          ),
        );
        return;
      }
      resolve({ stdout: stdout.trim(), stderr: stderr.trim() });
    });
  });
}

export default async function sendLabPurchaseConfirmation(data) {
  try {
    const email = data?.customer_email;
    const orderNumber = data?.order_number;
    if (!email || !orderNumber) {
      info(
        `lab-email: skip order_placed (email=${email || "∅"} order=${orderNumber || "∅"})`,
      );
      return;
    }

    const labRoot = resolveLab11Root();
    info(
      `lab-email: purchase-confirmation order=${orderNumber} to=${email}`,
    );
    const result = await runSend(labRoot, String(orderNumber));
    info(`lab-email: ok ${result.stdout.slice(0, 400)}`);
  } catch (e) {
    error(e);
  }
}
