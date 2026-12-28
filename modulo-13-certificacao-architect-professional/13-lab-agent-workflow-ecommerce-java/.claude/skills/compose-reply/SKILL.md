---
name: compose-reply
description: >
  Redige resposta ao cliente (PT-BR) após resolução do caso. Sem PII completa;
  sem prometer refund sem tool success.
---

# Compose reply

Com base no outcome do lead (`auto_refund` | `hitl_pending` | `hitl_denied` | `info_only`):

1. Tom: claro, empático, factual.
2. Inclua `order_id` e próximo passo.
3. Se refund executado: cite `refund_id` da tool (não invente).
4. Se HITL pendente: diga que análise financeira está em andamento.
5. Máscara e-mail/CPF via MCP `redact_pii` (mode=mask); não cole JSON bruto de tools na resposta ao cliente.
