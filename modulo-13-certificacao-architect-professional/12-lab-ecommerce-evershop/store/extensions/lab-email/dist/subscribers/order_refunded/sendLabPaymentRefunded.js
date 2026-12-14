/**
 * order_refunded (admin Reembolso) → e-mail payment-refunded (lab 11).
 */ import path from "node:path";
import { error, info } from "@evershop/evershop/lib/log";
import { resolveLab11Root, runLabEmailScript } from "../../lib/runLabEmail.js";
export default async function sendLabPaymentRefunded(data) {
    try {
        const orderId = data?.orderId;
        if (!orderId) {
            info("lab-email: skip order_refunded (sem orderId)");
            return;
        }
        const labRoot = resolveLab11Root();
        const amount = data?.amount != null ? String(data.amount) : "";
        const isFull = data?.isFullRefund === true ? "true" : data?.isFullRefund === false ? "false" : "";
        const transactionId = data?.transactionId ? String(data.transactionId) : "";
        info(`lab-email: payment-refunded orderId=${orderId} amount=${amount} full=${isFull}`);
        const argv = [
            path.join("mcp", "scripts", "send-payment-refunded.mjs"),
            String(orderId),
            amount,
            isFull,
            transactionId
        ];
        const result = await runLabEmailScript(labRoot, argv, "payment-refunded");
        info(`lab-email: ok ${result.stdout.slice(0, 400)}`);
    } catch (e) {
        error(e);
    }
}
