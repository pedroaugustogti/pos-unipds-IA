# lab-email

Subscriber `order_placed` → confirmação de compra com templates do lab 11.

## Fluxo

1. EverShop emite `order_placed` (ex.: COD no checkout).
2. `sendLabPurchaseConfirmation.js` chama:
   `11-lab-agent-workflow-ecommerce/mcp/scripts/send-purchase-from-order.mjs`
3. Lab 11 renderiza `purchase-confirmation` e envia via Wrangler (ou outbox).

## Config

`store/config/default.json`:

- `system.extensions` → `lab-email` **enabled**
- `system.notification_emails.order_confirmation.enabled` → **false** (evita SMTP core)

Override path: env `LAB11_ROOT`.

## Reinício

Reinicie `npm run dev` no `store/` após ativar a extension.
