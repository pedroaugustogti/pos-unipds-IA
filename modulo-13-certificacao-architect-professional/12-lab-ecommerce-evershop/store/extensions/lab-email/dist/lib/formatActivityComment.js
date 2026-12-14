/**
 * Formata comentários crus de order_activity (EverShop EN) para PT-BR legível.
 * @param {unknown} raw
 * @param {{ trackingNumber?: string|null, carrierName?: string|null }} [ctx]
 * @returns {{ title: string, detail: string|null, id: string|null, tracking: string|null }}
 */ export function formatActivityComment(raw, ctx = {}) {
    const text = String(raw ?? "").trim();
    if (!text) return {
        title: "—",
        detail: null,
        id: null,
        tracking: null
    };
    const trackingFromCtx = String(ctx.trackingNumber || "").trim() || null;
    const carrierFromCtx = String(ctx.carrierName || "").trim() || null;
    const money = (amount, currency)=>{
        const n = Number(String(amount).replace(",", "."));
        if (!Number.isFinite(n)) return `${amount} ${currency || ""}`.trim();
        try {
            return n.toLocaleString("pt-BR", {
                style: "currency",
                currency: String(currency || "BRL").toUpperCase()
            });
        } catch  {
            return `R$ ${n.toFixed(2).replace(".", ",")}`;
        }
    };
    const carrierLabel = (code)=>{
        const c = String(code || "").trim().toLowerCase();
        if (!c) return "—";
        if (c === "correios") return "Correios";
        if (c === "custom" || c === "other") return "Personalizado";
        return c.charAt(0).toUpperCase() + c.slice(1);
    };
    /** Label amigável (sem engolir o ID). */ const refKind = (id, kindLabel)=>{
        const s = String(id || "").trim();
        if (kindLabel) return kindLabel;
        if (/^cod[-_]?capture/i.test(s)) return "Captura (pagamento na entrega)";
        if (/^cod[-_]?refund/i.test(s)) return "Reembolso (pagamento na entrega)";
        if (/^cod[-_]?authorize/i.test(s)) return "Autorização (pagamento na entrega)";
        return null;
    };
    let m;
    m = text.match(/^Captured\s+([\d.,]+)\s+([A-Za-z]{3})\.\s*Transaction ID:\s*(.+)$/i);
    if (m) {
        const id = String(m[3]).trim();
        return {
            title: `Pagamento capturado · ${money(m[1], m[2])}`,
            detail: refKind(id),
            id,
            tracking: null
        };
    }
    m = text.match(/^Refunded\s+([\d.,]+)\s+([A-Za-z]{3})\.\s*Refund ID:\s*(.+)$/i);
    if (m) {
        const id = String(m[3]).trim();
        return {
            title: `Reembolso · ${money(m[1], m[2])}`,
            detail: refKind(id),
            id,
            tracking: null
        };
    }
    m = text.match(/^Shipment created\s*\((\d+)\s+items?,\s*carrier\s+([^)]+)\)$/i);
    if (m) {
        const n = Number(m[1]);
        const items = n === 1 ? "1 item" : `${n} itens`;
        const carrier = carrierFromCtx || carrierLabel(m[2]);
        return {
            title: `Envio criado · ${items}`,
            detail: `Transportadora: ${carrier}`,
            id: null,
            tracking: trackingFromCtx
        };
    }
    m = text.match(/^Order delivered\s*\((\d+)\s+shipments?\s+advanced\)$/i);
    if (m) {
        const n = Number(m[1]);
        return {
            title: "Pedido marcado como entregue",
            detail: n === 1 ? "1 envio atualizado" : `${n} envios atualizados`,
            id: null,
            tracking: trackingFromCtx
        };
    }
    m = text.match(/^Order canceled\s*(?:\((.+)\))?$/i);
    if (m) {
        return {
            title: "Pedido cancelado",
            detail: m[1] ? String(m[1]).trim() : null,
            id: null,
            tracking: null
        };
    }
    if (/^Order has been created$/i.test(text)) {
        return {
            title: "Pedido criado",
            detail: null,
            id: null,
            tracking: null
        };
    }
    if (/^Shipment information updated$/i.test(text)) {
        return {
            title: "Informações de envio atualizadas",
            detail: null,
            id: null,
            tracking: trackingFromCtx
        };
    }
    m = text.match(/^Shipping label voided\s*\(carrier\s+([^,]+),\s*tracking\s+(.+)\)$/i);
    if (m) {
        return {
            title: "Etiqueta de envio cancelada",
            detail: carrierLabel(m[1]),
            id: null,
            tracking: String(m[2]).trim() || trackingFromCtx
        };
    }
    m = text.match(/^Carrier update\s*\(([^)]+)\):\s*(.+)$/i);
    if (m) {
        const rest = String(m[2]).split(" — ");
        return {
            title: `Atualização da transportadora · ${carrierLabel(m[1])}`,
            detail: rest.map((p)=>p.trim()).filter(Boolean).join(" · ") || null,
            id: null,
            tracking: trackingFromCtx
        };
    }
    // Já legível / desconhecido — mantém
    return {
        title: text,
        detail: null,
        id: null,
        tracking: null
    };
}
