---
name: acme-api-conventions
description: Convencoes de API REST da Acme (versionamento, erros, paginacao, idempotencia). Use ao criar ou revisar endpoints.
---

# Convencoes de API Acme

- Versionamento no path: `/v1/...`.
- Erros: RFC 9457 (`application/problem+json`) com `type`, `title`, `status`, `detail`, `trace_id`.
- Paginacao por cursor (`next_cursor`), nunca offset em colecoes grandes.
- Mutacoes que geram efeito colateral (pagamento, envio) exigem header `Idempotency-Key`.
- Nenhum PII em logs; mascarar CPF/cartao.

Detalhes e exemplos: ver `reference/` (carregado sob demanda — progressive disclosure).
