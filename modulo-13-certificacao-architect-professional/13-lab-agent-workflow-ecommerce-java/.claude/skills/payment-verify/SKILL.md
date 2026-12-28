---
name: payment-verify
description: >
  Verifica o pagamento do pedido pela tool MCP verify_payment. Use antes de qualquer
  decisão de refund. Somente leitura.
---

# Payment verify

Entrada: `order_id` já validado pelo lookup.

1. `mcp__ecommerce__verify_payment` com o mesmo `order_id`.
2. Reporte `payment_status`, `amount_cents` e se o refund é elegível (precisa estar `captured`).
3. Se `amount_cents` > 10000 (R$100), marque que o gate HITL é do lead.
4. Sem `process_refund`. Sem escrita.
