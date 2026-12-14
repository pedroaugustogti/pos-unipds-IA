# lab-email

Subscribers EverShop → templates HTML do lab 11 (Wrangler / outbox).

| Evento EverShop | Botão admin | Template lab 11 |
|-----------------|-------------|-----------------|
| `order_placed` | Checkout (COD) | `purchase-confirmation` |
| `shipment_created` | **Criar envio** | `shipment-shipped` |
| `shipment_delivered` | **Marcar como entregue** | `shipment-delivered` |
| `shipment_status_changed` (`phase=canceled`) | **Cancelar envio** | `shipment-canceled` |
| `payment_captured` (via bootstrap) | **Capturar pagamento** | `payment-identified` |
| `order_refunded` | **Reembolso** | `payment-refunded` |

## Fluxo

1. Admin cria/cancela envio, marca entregue, captura pagamento, reembolsa (ou checkout gera `order_placed`).
2. EverShop emite o evento (pagamento: bootstrap `lab-email` emite `payment_captured` após `*_captured` / `paid`; reembolso: core `recordRefund` emite `order_refunded`).
3. Subscriber chama CLI do lab 11:
   - `mcp/scripts/send-purchase-from-order.mjs <order>`
   - `mcp/scripts/send-shipment-notification.mjs <shipmentId> <template>`
   - `mcp/scripts/send-payment-identified.mjs <orderId> [paymentStatus]`
   - `mcp/scripts/send-payment-refunded.mjs <orderId> [amount] [isFullRefund] [transactionId]`

## Config

Em `store/config/default.json`:

- `system.extensions` → `lab-email` **enabled**
- Core SMTP desligado para não duplicar:
  - `system.notification_emails.order_confirmation.enabled=false`
  - `system.notification_emails.shipment_created.enabled=false`
  - `system.notification_emails.shipment_delivered.enabled=false`
  - `system.notification_emails.order_refunded.enabled=false`

Opcional: `LAB11_ROOT`, `LAB_EMAIL_PROVIDER`.

## Transportadoras / rastreio

No bootstrap, `lab-email`:

- Anexa `generateTrackingUrl` ao carrier core **Custom / Other** → o modal **Criar envio** mostra **Número de rastreamento (opcional)**.
- Registra **Correios** (mesmo campo + URL de rastreio).

Sem isso o EverShop esconde o input (carrier sem capabilities).

## Dist

EverShop carrega `dist/` (subscribers + bootstrap). Após editar `src`, copie para `dist` e reinicie a loja.
