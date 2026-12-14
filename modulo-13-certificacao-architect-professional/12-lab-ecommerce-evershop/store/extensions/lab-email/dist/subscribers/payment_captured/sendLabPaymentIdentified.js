/**
 * payment_captured (admin Capturar pagamento) → e-mail payment-identified (lab 11).
 */ import path from "node:path";
import { error, info } from "@evershop/evershop/lib/log";
import { resolveLab11Root, runLabEmailScript } from "../../lib/runLabEmail.js";
export default async function sendLabPaymentIdentified(data) {
    try {
        const orderId = data?.orderId;
        if (!orderId) {
            info("lab-email: skip payment_captured (sem orderId)");
            return;
        }
        const labRoot = resolveLab11Root();
        const status = data?.paymentStatus ? String(data.paymentStatus) : "";
        info(`lab-email: payment-identified orderId=${orderId} status=${status}`);
        const argv = [
            path.join("mcp", "scripts", "send-payment-identified.mjs"),
            String(orderId)
        ];
        if (status) argv.push(status);
        const result = await runLabEmailScript(labRoot, argv, "payment-identified");
        info(`lab-email: ok ${result.stdout.slice(0, 400)}`);
    } catch (e) {
        error(e);
    }
}
