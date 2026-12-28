---
name: email-intake
description: >
  Parse de e-mail .eml de suporte Acme (From, Subject, order_id, intent).
  Use no início de todo caso de inbox.
---

# Email intake

Arquivo ou texto: `$ARGUMENTS` (path relativo ao repo, ex.: `data/inbox/01-refund-request.eml`)

1. Use a tool MCP `mcp__ecommerce__extract_email` com o conteúdo do e-mail. Não reimplemente o parser: o parse oficial está no módulo `inbox-core` (`EmlTextExtractor`).
2. Interprete o retorno: `intent`, `order_id`, `customer_hints`, `subject`.
3. Entregue resumo curto ao lead. Não chame outras tools MCP daqui.
4. PII: não copie e-mail, CPF ou telefone completos na resposta. Use o valor mascarado.
