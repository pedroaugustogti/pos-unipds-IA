---
paths:
  - "mcp-ecommerce-server/**"
  - "inbox-*/**"
  - "data/**"
---

# PII

- Em drafts ao cliente, `support_message` e logs: usar a tool MCP `redact_pii` (`mode=mask` por padrão; `mode=redact` → `[EMAIL]`/`[CPF]`/`[PHONE]`/`[CARD]`).
- Não copiar dados brutos de pedido/cliente para o chat do usuário final.
- Aprovações e audit: ids ok. Plaintext de e-mail/CPF/telefone só em argumentos internos de tool, quando obrigatório (ex. `claimant_email`).
- Não gravar `.eml` bruto em audit; se precisar de texto, passe por `redact_pii` antes.
- Logs JSON (`phase`, `correlationId`, …) nunca carregam PII completa nem segredos.
