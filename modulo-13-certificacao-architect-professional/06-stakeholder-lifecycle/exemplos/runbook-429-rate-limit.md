# Runbook — Alta taxa de 429 (rate limit) no assistente de sinistros

| Campo | Valor |
|-------|-------|
| Alerta | `rate_limit_429_ratio > 5% por 5 min` |
| Severidade | Sev3 (Sev2 se fila > 15 min ou perda de SLO) |
| Dono | ops-seguros (L1) → plataforma (L2) |
| Última revisão | 2026-12-07 |

## Sintomas
- Aumento de latência p95; respostas com `429`/`overloaded`; fila crescendo.

## Diagnóstico (≤ 10 min)
1. Dashboard **Tráfego**: RPM atual vs premissa A1 (≤ 120/min). Pico climático?
2. Dashboard **Tokens**: ITPM/OTPM. Cache hit rate caiu? (contexto grande reenviado sem cache)
3. Existe **loop de retry** sem backoff/jitter? Checar logs do wrapper.
4. Houve deploy/alteração de prompt nas últimas 24 h (contexto maior)?

## Ações
| Passo | Ação | Reversível |
|-------|------|------------|
| 1 | Confirmar backoff exponencial com jitter e `retry-after` respeitado | sim |
| 2 | Reduzir concorrência do worker (`MAX_CONCURRENCY` 32 → 12) | sim |
| 3 | Ativar fila e responder "em processamento" (modo assíncrono) | sim |
| 4 | Direcionar tarefas não interativas ao **Batch** | sim |
| 5 | Rotear rota de baixa criticidade a tier menor/fallback | sim |
| 6 | Abrir pedido de aumento de quota com o fornecedor (ver contato no manifesto) | — |

⚠️ **Nunca** reduzir idempotência: retries de tools com side effect exigem **idempotency key** (evitar pagamento/duplicidade).

## Escalonamento
- > 30 min sem melhora → L2 plataforma; > 60 min ou perda de SLO → gerente de incidente + comunicação ao cliente.

## Pós-incidente
- RCA em 5 dias úteis; atualizar premissa A1; ajustar capacity plan; revisar alerta.
