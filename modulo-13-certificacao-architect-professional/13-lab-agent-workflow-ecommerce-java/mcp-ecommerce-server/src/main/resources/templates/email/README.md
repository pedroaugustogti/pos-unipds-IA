# Templates de e-mail (HTML)

Pastas por tipo: `templates/email/html/outbound/<tipo>/` e `templates/email/html/support/<tipo>/`

| Arquivo | Cenário |
|---------|---------|
| `outbound/purchase/purchase-confirmation.html` | Confirmação de compra |
| `outbound/shipped/shipment-shipped.html` | Pedido enviado (admin Criar envio) |
| `outbound/delivered/shipment-delivered.html` | Pedido entregue (admin Marcar entregue) |
| `outbound/canceled/shipment-canceled.html` | Envio cancelado (admin Cancelar envio) |
| `outbound/identified/payment-identified.html` | Pagamento identificado (admin Capturar pagamento) |
| `outbound/refunded/payment-refunded.html` | Reembolso realizado (admin Reembolso) |
| `support/refund/support-refund.html` | Suporte — reembolso |
| `support/delivery/support-delivery.html` | Suporte — entrega / atraso |
| `support/payment/support-payment.html` | Suporte — pagamento |

## Sintaxe

- `{{chave}}` — texto escapado (HTML-safe)
- `{{{chave}}}` — HTML cru (ex.: lista de itens)

Assuntos: `subjectTemplate()` da `<Tipo>EmailStrategy` de cada tipo (pacote `<subgrupo>.email`).

## Placeholders comuns

| Chave | Uso |
|-------|-----|
| `store_name` | Nome da loja |
| `support_email` | Ex.: suporte@… |
| `customer_name` | Nome do cliente |
| `customer_email` | E-mail do cliente |
| `order_number` | Ex.: 10001 |
| `case_id` | ID do caso de suporte |
| `support_message` | Texto livre da resposta |

## Por template

**purchase-confirmation:** `order_date`, `order_total`, `payment_method`, `payment_status`, `items_html`

**support-refund:** `refund_status`, `refund_amount`, `refund_reason`; resumo do pedido (enrich): `order_status`, `order_payment_status`, `order_shipment_status`, `order_total`, `order_items_rows` (HTML, `{{{ }}}`); `support_message` só para texto livre do agente

**support-delivery:** `shipment_status`, `assessment`, `sla_days`, `tracking_code`

**support-payment:** `payment_method`, `payment_status`, `payment_amount`, `payment_transaction_id`

## Render

```js
import { renderEmailTemplate } from "../../mcp/src/lib/email-template.mjs";

const { subject, html } = await renderEmailTemplate("support-delivery", {
  store_name: "Acme Commerce",
  support_email: "suporte@guardiaofamilia.com.br",
  customer_name: "Pedro",
  customer_email: "pedro@example.com",
  order_number: "10001",
  shipment_status: "pending",
  assessment: "awaiting_fulfillment",
  sla_days: "7",
  tracking_code: "—",
  case_id: "delay-…",
  support_message: "Seu pedido está dentro do SLA de 7 dias.",
});
```

## MCP `send_email`

| Template | Modo | Extra |
|----------|------|--------|
| `support-*` | reply-only | `email_id` + `template_vars` |
| `purchase-confirmation` | outbound | checkout / EverShop `order_placed` |

```bash
# manual / smoke (outbox se EMAIL_SEND_PROVIDER=file)
npm run mcp:send-purchase -- 10001
```

EverShop (lab 12): extension `lab-email` escuta `order_placed` e chama o script acima.
