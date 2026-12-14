/**
 * shipment_status_changed (phase=canceled) → e-mail shipment-canceled (lab 11).
 */ import path from "node:path";
import { error, info } from "@evershop/evershop/lib/log";
import { resolveLab11Root, runLabEmailScript } from "../../lib/runLabEmail.js";
export default async function sendLabShipmentCanceled(data) {
    try {
        if (data?.phase !== "canceled" && data?.phase !== "cancelled") {
            return;
        }
        const shipmentId = data?.shipmentId;
        if (!shipmentId) {
            info("lab-email: skip shipment canceled (sem shipmentId)");
            return;
        }
        const labRoot = resolveLab11Root();
        info(`lab-email: shipment-canceled shipment=${shipmentId}`);
        const result = await runLabEmailScript(labRoot, [
            path.join("mcp", "scripts", "send-shipment-notification.mjs"),
            String(shipmentId),
            "shipment-canceled"
        ], "shipment-canceled");
        info(`lab-email: ok ${result.stdout.slice(0, 400)}`);
    } catch (e) {
        error(e);
    }
}
