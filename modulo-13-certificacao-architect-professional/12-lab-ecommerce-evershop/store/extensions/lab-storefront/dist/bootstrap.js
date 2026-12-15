/**
 * Status OMS/rollup em português (visão cliente + admin).
 */ import config from 'config';
import { addProcessor } from '@evershop/evershop/lib/util/registry';
const ROLLUP_PT = {
    pending: 'Pendente',
    partially_shipped: 'Parcialmente enviado',
    shipped: 'Enviado',
    partially_delivered: 'Parcialmente entregue',
    delivered: 'Entregue',
    partially_canceled: 'Parcialmente cancelado',
    canceled: 'Cancelado'
};
/** BR checkout: sem empresa / address_line_2; CEP sobe (troca com telefone). */ function reshapeAddressSchema(schema) {
    if (!schema?.fields?.length) return schema;
    const hide = new Set([
        'organization',
        'address_line_2',
        'address_line_3'
    ]);
    const fields = schema.fields.filter((f)=>!hide.has(f.id)).map((f)=>({
            ...f,
            pattern: f.pattern ? {
                ...f.pattern
            } : undefined
        }));
    const rowOf = {
        country: 0,
        recipient: 1,
        given_name: 1,
        family_name: 1,
        postal_code: 2,
        address_line_1: 3,
        dependent_locality: 4,
        locality: 5,
        administrative_area: 5,
        telephone: 6,
        sorting_code: 7
    };
    const tie = [
        'country',
        'recipient',
        'given_name',
        'family_name',
        'postal_code',
        'address_line_1',
        'dependent_locality',
        'locality',
        'administrative_area',
        'telephone',
        'sorting_code'
    ];
    fields.forEach((f)=>{
        if (rowOf[f.id] !== undefined) f.row = rowOf[f.id];
    });
    fields.sort((a, b)=>{
        const dr = (a.row ?? 99) - (b.row ?? 99);
        if (dr !== 0) return dr;
        return tie.indexOf(a.id) - tie.indexOf(b.id);
    });
    let row = 0;
    let prev;
    for (const f of fields){
        if (prev !== undefined && f.row !== prev) row += 1;
        prev = f.row;
        f.row = row;
    }
    return {
        ...schema,
        fields
    };
}
export default function bootstrap() {
    addProcessor('rollupDisplay', (display)=>{
        const out = {
            ...display
        };
        for (const [code, name] of Object.entries(ROLLUP_PT)){
            out[code] = {
                ...out[code] || {
                    badge: 'default'
                },
                name
            };
        }
        return out;
    });
    addProcessor('addressSchema', reshapeAddressSchema);
    config.util.setModuleDefaults('oms', {
        order: {
            shipmentStatus: {
                shipped: {
                    name: 'Enviado',
                    badge: 'warning',
                    phase: 'shipped'
                },
                delivered: {
                    name: 'Entregue',
                    badge: 'success',
                    phase: 'delivered'
                },
                canceled: {
                    name: 'Cancelado',
                    badge: 'destructive',
                    phase: 'canceled'
                }
            },
            paymentStatus: {
                pending: {
                    name: 'Pendente',
                    badge: 'default',
                    isDefault: true,
                    isCancelable: true
                },
                paid: {
                    name: 'Pago',
                    badge: 'success',
                    isCancelable: false,
                    isRefundable: true
                },
                canceled: {
                    name: 'Cancelado',
                    badge: 'destructive',
                    isCancelable: true
                },
                cod_pending: {
                    name: 'Pendente',
                    badge: 'default',
                    isDefault: false,
                    isCancelable: true,
                    isCapturable: true
                },
                cod_captured: {
                    name: 'Pago',
                    badge: 'success',
                    isDefault: false,
                    isCancelable: false,
                    isRefundable: true
                },
                cod_refunded: {
                    name: 'Reembolsado',
                    badge: 'destructive',
                    isDefault: false,
                    isCancelable: false,
                    isRefundable: false
                },
                cod_partial_refunded: {
                    name: 'Reembolso parcial',
                    badge: 'destructive',
                    isDefault: false,
                    isCancelable: false,
                    isRefundable: true
                }
            },
            status: {
                new: {
                    name: 'Novo',
                    badge: 'default',
                    isDefault: true,
                    next: [
                        'processing',
                        'canceled'
                    ]
                },
                processing: {
                    name: 'Em Andamento',
                    badge: 'default',
                    next: [
                        'completed',
                        'canceled'
                    ]
                },
                completed: {
                    name: 'Concluído',
                    badge: 'success',
                    next: [
                        'closed'
                    ]
                },
                canceled: {
                    name: 'Cancelado',
                    badge: 'destructive',
                    next: []
                },
                closed: {
                    name: 'Fechado',
                    badge: 'outline',
                    next: []
                }
            }
        }
    });
}
