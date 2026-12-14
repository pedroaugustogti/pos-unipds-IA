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
