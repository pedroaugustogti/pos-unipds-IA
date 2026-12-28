---
description: Orquestra o caso completo a partir de um .eml da inbox
argument-hint: data/inbox/01-refund-request.eml
---

Processe o caso de suporte no arquivo: **$ARGUMENTS**

Siga a orquestração do `CLAUDE.md`:

1. Subagent `email-triage` no path dado. Opcional: o CLI `--case=<path> --orchestrated` do módulo `app`.
2. Se houver customer → subagent `customer-lookup`.
3. Se houver order → subagent `payment-check`.
4. Se intent=refund e pagamento `captured`:
   - Skill `hitl-refund-gate` com `amount_cents` do pedido (o menor entre o pedido e o valor pedido no e-mail).
   - Se auto → `mcp__ecommerce__process_refund` com idempotência coerente. O hook `pre_refund_gate` ainda valida.
   - Se HITL → pare e instrua `/approve-refund {order_id}`. Não force a tool.
5. Skill `compose-reply` com o outcome (PII mascarada).
6. Cite o caso gerado em `data/cases/` e o audit se houver.
