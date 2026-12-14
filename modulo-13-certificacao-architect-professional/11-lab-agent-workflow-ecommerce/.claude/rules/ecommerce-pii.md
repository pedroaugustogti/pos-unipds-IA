---
paths:
  - "data/**"
  - "mcp/**"
---

# PII

- Em drafts ao cliente / `support_message` / logs: chamar MCP `redact_pii` (lib `mcp/src/lib/pii.mjs`).
- `mode=mask` (default) parcial; `mode=redact` → `[EMAIL]`/`[CPF]`/`[PHONE]`/`[CARD]`.
- Não copiar `data/store.json` inteiro para o chat do usuário final.
- Approvals e audit: ids ok; plaintext de e-mail/CPF/telefone só em tool args internos quando obrigatório (ex. `claimant_email`).
- `paths.writeEmlAudit=false`: não gravar `.eml` bruto; se precisar audit textual, passe por `redact_pii` antes.
