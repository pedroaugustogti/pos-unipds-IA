/**
 * shipment_created (admin "Criar envio") → e-mail shipment-shipped (lab 11).
 */ import path from "node:path";
import { error, info } from "@evershop/evershop/lib/log";
import { resolveLab11Root, runLabEmailScript } from "../../lib/runLabEmail.js";
export default async function sendLabShipmentShipped(data) {
    try {
        if (data?.notifyCustomer === false) {
            info("lab-email: skip shipment_created (notifyCustomer=false)");
            return;
        }
        const shipmentId = data?.shipmentId;
        if (!shipmentId) {
            info("lab-email: skip shipment_created (sem shipmentId)");
            return;
        }
        const labRoot = resolveLab11Root();
        info(`lab-email: shipment-shipped shipment=${shipmentId}`);
        const result = await runLabEmailScript(labRoot, [
            path.join("mcp", "scripts", "send-shipment-notification.mjs"),
            String(shipmentId),
            "shipment-shipped"
        ], "shipment-shipped");
        info(`lab-email: ok ${result.stdout.slice(0, 400)}`);
    } catch (e) {
        error(e);
    }
}
