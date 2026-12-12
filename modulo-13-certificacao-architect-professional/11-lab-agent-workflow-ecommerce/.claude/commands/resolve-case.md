---
description: Orquestra o caso completo a partir de um .eml da inbox
argument-hint: data/inbox/01-refund-request.eml
---

Processe o caso de suporte no arquivo: **$ARGUMENTS**

Siga a orquestração do `CLAUDE.md`:

1. Skill `email-intake` no path dado (ou Agent `email-triage`).
2. Se houver customer → Agent `customer-lookup`.
3. Se houver order → Agent `payment-check`.
4. Se intent=refund e pagamento `captured`:
   - Skill `hitl-refund-gate` com amount_cents do pedido (ou valor pedido no e-mail, o menor).
   - Se auto → `mcp__ecommerce__process_refund` com idempotency coerente.
   - Se hitl → pare e instrua `/approve-refund {order_id}` (não force a tool).
5. Skill `compose-reply` com o outcome.
6. Cite paths de audit em `data/audit/` se houver.
