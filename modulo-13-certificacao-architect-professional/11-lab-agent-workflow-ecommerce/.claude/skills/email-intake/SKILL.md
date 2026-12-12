---
name: email-intake
description: >
  Parse de e-mail .eml de suporte Acme (From, Subject, order_id, intent).
  Use no início de todo caso de inbox.
---

# Email intake

Arquivo: `$ARGUMENTS` (path relativo ao repo, ex.: `data/inbox/01-refund-request.eml`)

1. Rode o parser oficial (não reimplemente):

```bash
python .claude/skills/email-intake/scripts/parse_email.py "$ARGUMENTS"
```

2. Interprete o JSON: `intent`, `order_id`, `customer_hints`, `subject`.
3. Entregue resumo curto ao lead; não chame MCP daqui.
