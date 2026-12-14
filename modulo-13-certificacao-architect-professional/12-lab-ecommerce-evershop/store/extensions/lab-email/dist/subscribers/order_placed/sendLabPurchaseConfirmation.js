/**
 * order_placed → e-mail purchase-confirmation (templates lab 11).
 */ import path from "node:path";
import { error, info } from "@evershop/evershop/lib/log";
import { resolveLab11Root, runLabEmailScript } from "../../lib/runLabEmail.js";
export default async function sendLabPurchaseConfirmation(data) {
    try {
        const email = data?.customer_email;
        const orderNumber = data?.order_number;
        if (!email || !orderNumber) {
            info(`lab-email: skip order_placed (email=${email || "∅"} order=${orderNumber || "∅"})`);
            return;
        }
        const labRoot = resolveLab11Root();
        info(`lab-email: purchase-confirmation order=${orderNumber} to=${email}`);
        const result = await runLabEmailScript(labRoot, [
            path.join("mcp", "scripts", "send-purchase-from-order.mjs"),
            String(orderNumber)
        ], "purchase-confirmation");
        info(`lab-email: ok ${result.stdout.slice(0, 400)}`);
    } catch (e) {
        error(e);
    }
}
