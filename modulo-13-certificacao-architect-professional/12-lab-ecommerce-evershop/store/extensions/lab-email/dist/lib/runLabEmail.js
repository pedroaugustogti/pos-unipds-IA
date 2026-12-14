/**
 * Helpers compartilhados: resolve lab 11 + spawn CLI de e-mail.
 */ import { spawn } from "node:child_process";
import { existsSync } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
const __dirname = path.dirname(fileURLToPath(import.meta.url));
export function resolveLab11Root() {
    if (process.env.LAB11_ROOT && existsSync(process.env.LAB11_ROOT)) {
        return path.resolve(process.env.LAB11_ROOT);
    }
    // src/lib → modulo-13/11-lab-agent-workflow-ecommerce
    const candidate = path.resolve(__dirname, "../../../../../../11-lab-agent-workflow-ecommerce");
    if (existsSync(path.join(candidate, "config", "mcp.json"))) {
        return candidate;
    }
    throw new Error(`lab-email: lab 11 não encontrado em ${candidate}. Defina LAB11_ROOT.`);
}
/**
 * @param {string} labRoot
 * @param {string[]} argv script relativo + args
 * @param {string} label
 */ export function runLabEmailScript(labRoot, argv, label) {
    const scriptRel = argv[0];
    const script = path.join(labRoot, scriptRel);
    const args = argv.slice(1);
    return new Promise((resolve, reject)=>{
        const env = {
            ...process.env
        };
        if (!process.env.LAB_EMAIL_PROVIDER) {
            delete env.EMAIL_SEND_PROVIDER;
        } else {
            env.EMAIL_SEND_PROVIDER = process.env.LAB_EMAIL_PROVIDER;
        }
        const child = spawn(process.execPath, [
            script,
            ...args
        ], {
            cwd: labRoot,
            env,
            stdio: [
                "ignore",
                "pipe",
                "pipe"
            ],
            windowsHide: true
        });
        let stdout = "";
        let stderr = "";
        const timer = setTimeout(()=>{
            child.kill();
            reject(new Error(`lab-email: ${label} timed out (120s)`));
        }, 120_000);
        child.stdout?.setEncoding("utf8");
        child.stderr?.setEncoding("utf8");
        child.stdout?.on("data", (c)=>{
            stdout += c;
        });
        child.stderr?.on("data", (c)=>{
            stderr += c;
        });
        child.on("error", (err)=>{
            clearTimeout(timer);
            reject(err);
        });
        child.on("close", (code)=>{
            clearTimeout(timer);
            if (code !== 0) {
                reject(new Error(`lab-email: ${label} exit ${code}: ${(stderr || stdout).trim().slice(0, 600)}`));
                return;
            }
            resolve({
                stdout: stdout.trim(),
                stderr: stderr.trim()
            });
        });
    });
}
