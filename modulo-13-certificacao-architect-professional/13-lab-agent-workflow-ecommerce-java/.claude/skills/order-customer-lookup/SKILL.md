---
name: order-customer-lookup
description: >
  Confirma cliente e pedido pelas tools MCP de leitura (lookup_customer e lookup_order).
  Use depois do intake, antes de qualquer decisão de refund. Somente leitura.
---

# Order and customer lookup

Entrada: `claimant_email` (From do ticket) e `order_id` do intake. Nunca invente nenhum dos dois.

1. `mcp__ecommerce__lookup_customer` com `claimant_email`. Se der `ownership_mismatch`, pare e reporte.
2. `mcp__ecommerce__lookup_order` com `order_id`.
3. Devolva ≤ 6 linhas: `customer_id`, status do pedido, total em centavos, e-mail mascarado.
4. Sem `process_refund`, sem escrita.
