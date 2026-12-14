/**
 * shipment_delivered (admin "Marcar como entregue") → e-mail shipment-delivered (lab 11).
 */ import path from "node:path";
import { error, info } from "@evershop/evershop/lib/log";
import { resolveLab11Root, runLabEmailScript } from "../../lib/runLabEmail.js";
export default async function sendLabShipmentDelivered(data) {
    try {
        const shipmentId = data?.shipmentId;
        if (!shipmentId) {
            info("lab-email: skip shipment_delivered (sem shipmentId)");
            return;
        }
        const labRoot = resolveLab11Root();
        info(`lab-email: shipment-delivered shipment=${shipmentId}`);
        const result = await runLabEmailScript(labRoot, [
            path.join("mcp", "scripts", "send-shipment-notification.mjs"),
            String(shipmentId),
            "shipment-delivered"
        ], "shipment-delivered");
        info(`lab-email: ok ${result.stdout.slice(0, 400)}`);
    } catch (e) {
        error(e);
    }
}
