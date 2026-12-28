---
name: email-intake
description: >
  Lê o e-mail .eml de suporte Acme e extrai From, Subject, order_id e intent para o lead.
  Use no início de todo caso de inbox. Sem tool MCP de parse (extract_email não está portada no Java).
---

# Email intake (Java)

Entrada: arquivo `$ARGUMENTS` (path relativo ao repo, ex.: `data/inbox/01-refund-request.eml`) ou o texto em `{{EML}}`.

1. Leia o `.eml` com Read. Não chame `mcp__ecommerce__extract_email`: a tool lança "ainda não portado" no servidor Java.
2. Identifique:
   - `From` (remetente, usado como `claimant_email` em todas as tools seguintes);
   - `Subject`;
   - `order_id` (somente se estiver no corpo ou no assunto; nunca invente);
   - `intent`: `refund`, `payment_status` ou `other`.
3. Entregue ao lead um resumo de até 8 linhas. Não chame tools MCP daqui: lookup e pagamento ficam com o lead.
4. Se faltar `order_id`, diga ao lead o que perguntar ao cliente.
5. PII: não copie e-mail, CPF ou telefone completos. Use o valor mascarado (`redact_pii` com `mode=mask`, se precisar).
