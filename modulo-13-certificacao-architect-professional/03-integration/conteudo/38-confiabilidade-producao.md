# 3.8 — Controles de confiabilidade em produção

> **CCAR-P · D3 Integration (21%) · Skill 3.8**
> Fontes: Exam Guide v1.1 (**Amostra 2**) · [Anthropic — Rate limits](https://docs.anthropic.com/en/api/rate-limits) · [Anthropic — Errors](https://docs.anthropic.com/en/api/errors) · [Anthropic SDKs (retries automáticos)](https://docs.anthropic.com/en/api/client-sdks) · [Batch processing](https://docs.anthropic.com/en/docs/build-with-claude/batch-processing) · [Tool use — handling tool results / errors](https://docs.anthropic.com/en/docs/agents-and-tools/tool-use/implement-tool-use) · [Stripe — Idempotent requests](https://docs.stripe.com/api/idempotent_requests) · [AWS Builders' Library — Timeouts, retries and backoff with jitter](https://aws.amazon.com/builders-library/timeouts-retries-and-backoff-with-jitter/)

## Objetivo

Analisar padrões de falha em traces/throughput e especificar controles — **rate-limit, retry/backoff, idempotência para tools com side effects, fallback routing** — **sem produzir efeitos duplicados**.

## Conceitos

### Taxonomia de falhas

| Falha | Exemplo | Seguro retry? | Controle |
|-------|---------|:-------------:|----------|
| **Rate limit** | HTTP 429 (`retry-after`) | Sim, com backoff | Backoff exponencial + jitter; respeitar `retry-after`; fila; throttle client-side |
| **Overload / 5xx** | 529 `overloaded_error`, 500/503 | Sim, limitado | Backoff + **fallback routing** (outro modelo/região/provider) |
| **Erro de validação / 4xx (400, 401, 403, 404)** | Argumento inválido, permissão | **Não** | Corrigir; devolver erro ao modelo; não retry cego |
| **Timeout pré-execução** | Conexão nunca chegou | Sim | Retry |
| **Timeout PÓS-execução** (ack perdido) | Cliente desiste, servidor executou | **Só com idempotência** | **Idempotency key** |
| **Falha parcial multi-passo** | 3 de 5 tools executaram | Depende | Saga/compensação, checkpoint, idempotência por passo |
| **Resposta truncada / `max_tokens`** | Saída cortada | Reexecutar com ajuste | Validar `stop_reason` |

### O problema central: timeout após execução (Amostra 2 do Exam Guide)

Cenário: pico → 429 → wrapper faz retry com backoff → tool **já executou** o reembolso antes do timeout no client → retry **reexecuta** → reembolso duplicado.

```
Client ──refund(R$100)──▶ Tool ──executa──▶ ✔ (reembolso criado)
   ✖ timeout (resposta perdida)
Client ──retry refund(R$100)──▶ Tool ──executa de novo──▶ ✔✔ DUPLICADO
```

**Resposta correta: idempotency key** (B). A tool/serviço guarda `chave → resultado` e, em retry com a mesma chave, **devolve o resultado original** sem reexecutar.

| Opção da amostra | Avaliação |
|------------------|-----------|
| A. Aumentar timeout / reduzir retries | Só reduz a frequência da race; não elimina |
| **B. Idempotency key** | ✅ Remove a causa raiz: retry vira seguro |
| C. Enviar em batch no pico | Batch não é para ação síncrona com side effect; não resolve duplicidade |
| D. Instruir o modelo a checar antes | Retry ocorre no **wrapper**, onde o modelo não vê o estado anterior; não enforceable |

### Idempotency keys — desenho correto

| Regra | Detalhe |
|-------|---------|
| **Gerada uma vez** por *intenção* (antes do 1º envio) | Reusada em **todos** os retries; nunca regenerar por tentativa |
| Escopo | Por operação lógica (ex.: `refund:{order_id}:{reason_id}` ou UUID persistido) |
| **Determinística da intenção** quando possível | Evita duplicata mesmo após reinício do agente/novo turn |
| Armazenamento no servidor | `key → {request_hash, status, response}` com TTL (24 h+) e **atomicidade** (unique constraint / `SET NX`) |
| Mesmo key + **payload diferente** | Rejeitar (409/422) — evita abuso/bug |
| Em andamento | Retornar 409/aguardar (evita execução concorrente) |
| Response cacheado | Retry devolve **o resultado original** (inclusive erro determinístico) |
| Vive **no wrapper/camada de tool**, não no prompt | Modelo não deve ser responsável por dedupe |

Alternativas/complementos: **upsert/PUT** idempotente por natureza; **dedupe por chave natural** (`order_id` + tipo) com unique constraint; **outbox**; **saga** com compensação; verificação de estado ("já existe reembolso para essa ordem?") **no servidor**, atômica.

### Retry/backoff

- Exponencial: `delay = min(cap, base × 2^n)`, com **jitter** (full jitter) para evitar *thundering herd*.
- Respeitar `retry-after` (429).
- **Orçamento de retry** (máx. tentativas e deadline total); evitar **retry storm** em camadas empilhadas (camada A × camada B × SDK = amplificação multiplicativa → retry em **uma** camada).
- Só retry de erros **transitórios** e operações **idempotentes** (ou com key).
- Circuit breaker: parar de bater em dependência degradada.
- Os SDKs da Anthropic já fazem retry automático (configurável `max_retries`) — não duplicar sem necessidade.

### Rate-limit

- Limites por organização/tier (RPM, ITPM, OTPM). Headers `anthropic-ratelimit-*` e `retry-after`.
- **Client-side**: token bucket / semáforo de concorrência; fila com prioridade.
- Reduzir pressão: **prompt caching** (tokens cacheados normalmente não contam contra ITPM em vários modelos — verificar docs atuais), prompts menores, **Batch API** para trabalho **não interativo** (limites separados, ~50% custo, assíncrono ≤ 24 h).
- Aumentar tier / pedir aumento de limite quando é necessidade estrutural.

### Fallback routing

| Gatilho | Fallback |
|---------|----------|
| 529/5xx persistente no modelo primário | Modelo alternativo (mesmo provider/tier inferior) ou outro provider/região (Bedrock/Vertex) |
| Rate-limit sustentado | Rotear para pool/conta/região com folga; degradar para modelo menor |
| Tool crítica indisponível | Tool equivalente, cache, modo degradado, **fila** para reprocessar |
| Ação de alto stakes sem confirmação | **Não** fazer fallback silencioso; escalar a humano |

Fallback deve preservar **semântica de efeito**: reroteamento + retry de uma ação não idempotente também duplica. A **idempotency key viaja junto** ao fallback.

### Tool results e o loop do agente

- Erros de tool → devolver `is_error: true` com mensagem **acionável** (o modelo pode corrigir args). Não esconder falhas.
- Diferenciar para o modelo: **falha definitiva** vs. **resultado desconhecido** ("timeout: operação pode ter sido executada; use `get_refund_status`").
- Para ações com side effect: preferir pares **`do_x` + `get_x_status`** e retornar `status: "already_processed"` com resultado original.

## Armadilhas

| Armadilha | Por quê erra |
|-----------|--------------|
| Retry cego de operação não idempotente | Duplica efeito (a Amostra 2) |
| Gerar nova idempotency key a cada retry | Anula a proteção |
| Idempotência só no prompt do modelo | Retry acontece fora da visão do modelo |
| Aumentar timeout "para resolver" | Nunca elimina a race; só diminui |
| Batch para ação síncrona/transacional | Semântica e latência inadequadas |
| Backoff sem jitter | Thundering herd, 429 persistente |
| Retry em várias camadas | Amplificação exponencial de carga |
| Retry em 4xx de validação | Falha determinística; desperdício |
| Fallback para outro provider sem propagar a key | Duplicação cross-provider |
| Chave sem TTL/atomicidade | Race entre requisições concorrentes |
| Tratar timeout como "falhou" | Pode ter executado: estado **desconhecido** |

**Heurística:** *side effect + retry/timeout ⇒ idempotency key* (no servidor/wrapper). *Rate-limit ⇒ backoff+jitter+throttle/fila (+ cache/batch se não interativo).* *Indisponibilidade ⇒ fallback routing preservando a key.*

## Exemplo corporativo

**E-commerce — agente de reembolsos (picos de Black Friday):**

1. `issue_refund(order_id, amount, idempotency_key)` — chave = `sha256(order_id|reason|amount)` persistida na criação do ticket.
2. Serviço de pagamentos: tabela `idempotency_keys(key PK, request_hash, status, response, created_at)`; insert atômico; em replay devolve `response` original.
3. Wrapper: retry **só** nele (SDK `max_retries` do LLM = 2; wrapper de tool = 3), backoff full jitter, deadline total 20 s.
4. Rate limit: semáforo de concorrência + fila; modelo primário → fallback para tier menor em 529 sustentado; ação financeira > R$ X vai para fila de aprovação humana.
5. Monitoria ([3.4](./34-instrumentacao-monitoramento.md)): alerta em reembolsos com mesmo `order_id` > 1; métrica de `idempotent_replay`.

Código completo: [`exemplos/idempotency-payments.ts`](../exemplos/idempotency-payments.ts) · [`exemplos/idempotency-payments.md`](../exemplos/idempotency-payments.md) · [`exemplos/resilience-retry-fallback.ts`](../exemplos/resilience-retry-fallback.ts).

```ts
// Chave gerada UMA vez por intenção; reutilizada em todo retry
const idempotencyKey = `refund:${orderId}:${reasonId}`;
await withRetry(() => payments.refund({ orderId, amount }, { idempotencyKey }));
```

## Checklist

- [ ] Explico por que timeout pós-execução + retry duplica efeito
- [ ] Justifico B na Amostra 2 e refuto A, C e D
- [ ] Desenho idempotency key (escopo, TTL, atomicidade, payload hash)
- [ ] Especifico backoff exponencial + jitter + `retry-after` + orçamento
- [ ] Defino fallback routing que propaga a idempotency key
- [ ] Sei quando Batch API é (e não é) apropriada

## Ver também

- [3.3 Restrição de desempenho](./33-restricao-desempenho.md) · [3.4 Instrumentação](./34-instrumentacao-monitoramento.md) · [3.1 Least-privilege](./31-least-privilege-tools.md)
- [ESTUDO.md](./ESTUDO.md)
- Exemplos: [idempotency-payments.md](../exemplos/idempotency-payments.md) · [idempotency-payments.ts](../exemplos/idempotency-payments.ts) · [resilience-retry-fallback.ts](../exemplos/resilience-retry-fallback.ts)
- Guia PT (Amostra 2): [Exam Guide](../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
