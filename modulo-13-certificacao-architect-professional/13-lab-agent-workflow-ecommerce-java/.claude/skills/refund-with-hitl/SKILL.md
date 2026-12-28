---
name: refund-with-hitl
description: >
  Decide e executa, quando permitido, o refund pelo lead, com o gate HITL (auto até R$100,
  aprovação humana acima). Use só no lead, depois de lookup e payment-verify.
---

# Refund with HITL

Só o lead usa esta skill. Subagents não têm `process_refund`.

1. Pré-condições: pagamento `captured` (de `payment-verify`) e `order_id` real.
2. Rode a skill `hitl-refund-gate` com `amount_cents`, `reason_id` e `currency`.
3. Se `decision=auto` → chamar `mcp__ecommerce__process_refund`. O hook `pre_refund_gate` valida de novo. Use idempotência coerente com o caso.
4. Se `decision=hitl` → **não** chame a tool. Peça ao humano o comando de aprovação (`/approve-refund {order_id}`). A aprovação é de uso único, por 24 h, e vinculada aos args.
5. Nunca aprove por confiança do modelo. Gate é código + arquivo de aprovação.
6. Refund executado: cite o `refund_id` que a tool devolveu. Não invente.
