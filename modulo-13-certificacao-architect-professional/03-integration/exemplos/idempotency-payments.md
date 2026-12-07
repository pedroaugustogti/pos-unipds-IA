# Caso: reembolsos duplicados após timeout (idempotência)

> Skill **3.8** · Fontes: Exam Guide v1.1 (Amostra 2) · [Anthropic — Errors](https://docs.anthropic.com/en/api/errors) · [Rate limits](https://docs.anthropic.com/en/api/rate-limits) · [Stripe — Idempotent requests](https://docs.stripe.com/api/idempotent_requests) · [AWS — Timeouts, retries and backoff with jitter](https://aws.amazon.com/builders-library/timeouts-retries-and-backoff-with-jitter/)
> Código: [`idempotency-payments.ts`](./idempotency-payments.ts) · [`resilience-retry-fallback.ts`](./resilience-retry-fallback.ts)

## Cenário corporativo

E-commerce em Black Friday. O agente registra reembolsos via tool `issue_refund`. No pico, a camada de integração recebe muitos 429; o client wrapper faz retry com backoff exponencial. No dia seguinte, o financeiro reporta **reembolsos duplicados**. Traces: cada duplicata corresponde a uma request que deu **timeout no client depois de a tool já ter executado**.

## Linha do tempo da falha

```
t0  client → refund(order=991, R$100)
t1  tool executa → reembolso #A criado ✔
t2  resposta atrasada/perdida → client timeout ✖
t3  wrapper retry (backoff) → refund(order=991, R$100)
t4  tool executa de novo → reembolso #B criado ✔✔   ← DUPLICADO
```

## Opções (Amostra 2)

| Opção | Efeito | Veredito |
|-------|--------|:--------:|
| A. Aumentar timeout + reduzir retries | Reduz a frequência da race; ela continua existindo; menos resiliência a 429 | ❌ |
| **B. Idempotency key por chamada** | Retry devolve o **resultado original**; elimina a causa raiz | ✅ |
| C. Batch em picos | Batch é assíncrono e inadequado para ação síncrona com side effect; não resolve duplicidade | ❌ |
| D. Prompt: "cheque pagamento existente" | Retry está no wrapper (modelo não vê); não enforceable; dependente do modelo | ❌ |

## Solução

1. **Chave gerada uma vez por intenção** (`sha256(order|reason|amount)` ou UUID persistido no ticket) e **reusada em todos os retries**.
2. **Servidor** (serviço de pagamentos): tabela `idempotency_keys` com insert atômico.

```sql
CREATE TABLE idempotency_keys (
  key          text PRIMARY KEY,
  request_hash text NOT NULL,
  state        text NOT NULL CHECK (state IN ('in_progress','done')),
  response     jsonb,
  created_at   timestamptz NOT NULL DEFAULT now()
);
-- tentativa: INSERT ... ON CONFLICT (key) DO NOTHING; se 0 linhas → replay/conflito
-- TTL: job remove > 24-72h
```

3. **Mesma key + payload diferente** → 422/409. **In progress** → 409 (cliente aguarda e retenta).
4. **Wrapper**: retry só para erros transitórios (429/5xx/timeout), backoff com full jitter, respeita `retry-after`, **deadline** total; retry em **uma** camada (SDK `maxRetries: 0` se o wrapper retenta).
5. **Resultado ao modelo**: `status: "already_processed"` com o refund original — o modelo não tenta "corrigir".
6. **Fallback routing** reutiliza a **mesma key**.

## Snippet central

```ts
const key = refundKey({ orderId, amountCents, reasonId });   // 1x por intenção
const result = await issueRefundTool(
  (k, r) => payments.refundIdempotent(k, r),                  // servidor aplica dedupe
  { orderId, amountCents, reasonId },
);
return toToolResult(result);                                  // already_processed | succeeded
```

## Monitoria (3.4)

| Métrica | Alerta |
|---------|--------|
| `refund_duplicates_total` (mesmo `order_id`/valor > 1 em 24h) | > 0 |
| `idempotent_replay_total` | Tendência (indica retries/timeouts) |
| `payment_timeouts_total` por rota | Pico |
| 429 por minuto vs. concorrência | Ajustar semáforo/tier |

## Testes sugeridos

```ts
test("retry após timeout pós-execução não duplica", async () => {
  const gateway = flakyGateway({ failResponseOnce: true });   // executa e perde a resposta
  const r = await issueRefundTool(callThroughServer(gateway), req);
  expect(gateway.executions).toBe(1);
  expect(r.replayed).toBe(true);
});
test("mesma key com payload diferente → conflito", async () => { /* ... */ });
test("requests concorrentes com mesma key executam 1 vez", async () => { /* ... */ });
```

## Armadilhas

- Regenerar a key por tentativa.
- Idempotência apenas no prompt.
- Deletar a key em **timeout** (resultado desconhecido) — consulte o status no gateway antes.
- Key sem TTL/atomicidade.
- Retry em várias camadas multiplica carga.

## Ver também

- [3.8](../conteudo/38-confiabilidade-producao.md) · [observabilidade-agentic-otel.md](./observabilidade-agentic-otel.md) · [mcp-least-privilege-server.md](./mcp-least-privilege-server.md)
