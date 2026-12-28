---
name: compose-reply
description: >
  Redige resposta ao cliente (PT-BR) após resolução do caso e envia com send_email.
  Sem PII completa; sem prometer refund sem sucesso de process_refund.
---

# Compose reply (Java)

Com base no `outcome` do lead: `auto_refund` | `hitl_pending` | `no_refund` | `needs_info` | `denied` (mesmos valores de `caseflow/src/main/resources/prompts/lead.md`).

1. Tom: claro, empático, factual.
2. Inclua `order_id` e o próximo passo.
3. Se refund executado (`process_refund` com sucesso): cite o `refund_id` retornado pela tool. Não invente.
4. Se `hitl_pending`: diga que a análise financeira está em andamento e que o refund depende de aprovação humana.
5. Se `needs_info`: peça ao cliente apenas o dado faltante (ex.: pedido da compra).
6. Se `denied` ou `no_refund`: explique o motivo em uma frase, sem jargão interno.
7. Máscara de e-mail/CPF/telefone via MCP `redact_pii` (`mode=mask`). Não cole JSON bruto de tools na resposta.
8. Envie com `send_email` (sem pedir confirmação):
   - `to`: o `From` do e-mail recebido;
   - `template`: `support-*` adequado ao outcome (lista em `mcp-ecommerce-server/src/main/resources/templates/email/README.md`); templates `purchase-*` são negados pelo hook;
   - `email_id` do e-mail recebido e `in_reply_to` do Message-ID, para o hook aceitar e a thread ficar correta;
   - `idempotency_key` derivada do `order_id` e do outcome, para reenvio não duplicar.
