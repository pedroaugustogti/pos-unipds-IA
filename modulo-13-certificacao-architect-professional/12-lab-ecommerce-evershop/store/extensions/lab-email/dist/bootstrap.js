/**
 * lab-email bootstrap:
 * - payment_captured (Capturar pagamento → e-mail)
 * - carriers com generateTrackingUrl → campo "Número de rastreamento" no Criar envio
 */ import { emit } from "@evershop/evershop/lib/event";
import { getCarrier, hookAfterChangePaymentStatus, registerCarrier } from "@evershop/evershop/oms/services";
import { error, info } from "@evershop/evershop/lib/log";
function isPaymentIdentifiedStatus(status) {
    const s = String(status || "").toLowerCase();
    return s === "paid" || s.endsWith("_captured");
}
/** URL pública de rastreio (habilita o input no admin). */ function trackingUrlFor(trackingNumber) {
    const code = String(trackingNumber || "").trim();
    if (!code) return null;
    return `https://www.google.com/search?q=${encodeURIComponent(code + " rastreio")}`;
}
function correiosTrackingUrl({ trackingNumber }) {
    const code = String(trackingNumber || "").trim();
    if (!code) return null;
    return `https://rastreamento.correios.com.br/app/index.php?objetos=${encodeURIComponent(code)}`;
}
export default function bootstrap() {
    // Core "custom" esconde o campo de rastreio (sem capabilities). Anexa
    // generateTrackingUrl no objeto registrado para o modal Criar envio mostrar
    // "Número de rastreamento (opcional)".
    const custom = getCarrier("custom");
    if (custom && typeof custom.generateTrackingUrl !== "function") {
        custom.generateTrackingUrl = ({ trackingNumber })=>trackingUrlFor(trackingNumber);
        info("lab-email: custom carrier → tracking input habilitado");
    }
    try {
        registerCarrier({
            code: "correios",
            name: "Correios",
            description: "Envio pelos Correios (Brasil) com código de rastreio",
            generateTrackingUrl: correiosTrackingUrl
        });
        info("lab-email: carrier Correios registrado");
    } catch (e) {
        // Já registrado (hot reload) — ignora.
        info(`lab-email: Correios skip: ${e.message}`);
    }
    // hookAfter sempre prefixa o return value: (result, ...args).
    // Tipos de hookAfterChangePaymentStatus omitem isso — não confiar neles.
    hookAfterChangePaymentStatus(async function LabEmitPaymentCaptured(_orderResult, orderId, status) {
        try {
            const oid = orderId ?? this?.orderId;
            const st = status ?? this?.status;
            if (!isPaymentIdentifiedStatus(st)) return;
            // Emit after the caller commits (no shared tx connection).
            setImmediate(()=>{
                emit("payment_captured", {
                    orderId: oid,
                    paymentStatus: st
                }).then(()=>info(`lab-email: emit payment_captured orderId=${oid} status=${st}`), (e)=>error(e));
            });
        } catch (e) {
            error(e);
        }
    });
}
