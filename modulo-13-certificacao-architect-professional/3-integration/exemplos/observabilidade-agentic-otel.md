# Observabilidade agentic: traces, métricas e invariantes

> Skill **3.4** · Fontes: [Claude Code — Monitoring](https://docs.anthropic.com/en/docs/claude-code/monitoring-usage) · [Claude Code — Hooks](https://docs.anthropic.com/en/docs/claude-code/hooks) · [OpenTelemetry GenAI semconv](https://opentelemetry.io/docs/specs/semconv/gen-ai/) · [Usage & Cost API](https://docs.anthropic.com/en/api/usage-cost-api)

## Cenário corporativo (falha silenciosa)

Logística, 200k tarefas/dia. Após mudança de prompt, o agente passou a **confirmar reagendamentos ao cliente sem chamar `update_delivery`** (tratava erro da tool como sucesso). Uptime 100%, latência estável; 3 dias até a reclamação. Lacunas: sem erro **por tool**, sem **outcome verificado**, traces não retidos, sem canary de prompt.

## O que teria detectado

| Monitor | Sinal | Teria pego? |
|---------|-------|:-----------:|
| Invariante `confirmações_ao_cliente / update_delivery_ok ≈ 1` | Razão disparou para > 1 | ✅ imediato |
| Erro por tool (`tool.outcome=error` por `tool.name`) | `update_delivery` com 18% erro | ✅ |
| Eval online (1% amostrado, checa estado no sistema de entregas) | Divergência confirmação × estado | ✅ |
| Canary do prompt + comparação com baseline | Queda de success rate no canary | ✅ pré-100% |
| Uptime / 5xx / latência | Normais | ❌ |

## 1. Instrumentação de tool call (OTel)

```ts
import { trace, metrics, SpanStatusCode } from "@opentelemetry/api";

const tracer = trace.getTracer("agent-runtime");
const meter = metrics.getMeter("agent-runtime");
const toolCalls = meter.createCounter("agent.tool.calls");
const toolErrors = meter.createCounter("agent.tool.errors");
const toolLatency = meter.createHistogram("agent.tool.latency_ms");
const retries = meter.createCounter("agent.tool.retries");

const SECRET = /(sk-[A-Za-z0-9_-]{16,}|Bearer\s+[A-Za-z0-9._-]+|\b\d{3}\.\d{3}\.\d{3}-\d{2}\b)/g;
const redact = (s: string) => s.replace(SECRET, "[REDACTED]");

export async function traced<T>(ctx: RunCtx, name: string, args: unknown, fn: () => Promise<T>): Promise<T> {
  return tracer.startActiveSpan(`tool.${name}`, async (span) => {
    const attrs = { "tool.name": name, "agent.id": ctx.agentId, "tenant": ctx.tenant, "prompt.version": ctx.promptVersion, "model": ctx.model };
    span.setAttributes({ ...attrs, "session.id": ctx.sessionId, "tool.args": redact(JSON.stringify(args)).slice(0, 2000) });
    const t0 = performance.now();
    toolCalls.add(1, attrs);
    try {
      const out = await fn();
      span.setAttribute("tool.outcome", "ok");
      return out;
    } catch (e) {
      toolErrors.add(1, attrs);
      span.setAttribute("tool.outcome", "error");
      span.setStatus({ code: SpanStatusCode.ERROR, message: redact(String(e)) });
      throw e;
    } finally {
      toolLatency.record(performance.now() - t0, attrs);
      span.end();
    }
  });
}
```

## 2. Span por turn do modelo (tokens, cache, stop_reason)

```ts
const res = await client.messages.create(params);
span.setAttributes({
  "llm.stop_reason": res.stop_reason ?? "",
  "llm.input_tokens": res.usage.input_tokens,
  "llm.output_tokens": res.usage.output_tokens,
  "llm.cache_read_tokens": res.usage.cache_read_input_tokens ?? 0,
  "llm.cache_creation_tokens": res.usage.cache_creation_input_tokens ?? 0,
  "llm.request_id": (res as any)._request_id ?? "",   // para suporte/debug
});
```

## 3. Invariante de outcome (checagem determinística)

```ts
// Após a resposta ao cliente: confirmar efeito no sistema de registro
export async function verifyOutcome(run: RunRecord) {
  if (run.claimedRescheduled) {
    const actual = await deliveries.get(run.deliveryId);
    const ok = actual.windowStart.getTime() === run.newWindowStart.getTime();
    outcomeCounter.add(1, { verified: String(ok), tenant: run.tenant, "prompt.version": run.promptVersion });
    if (!ok) alert("silent_failure_suspected", { run: run.id });
  }
}
```

## 4. Alertas sugeridos (Prometheus-style)

```yaml
- alert: ToolErrorRateHigh
  expr: sum(rate(agent_tool_errors[5m])) by (tool_name) / sum(rate(agent_tool_calls[5m])) by (tool_name) > 0.05
  for: 10m
- alert: OutcomeMismatch
  expr: sum(rate(agent_outcome_total{verified="false"}[15m])) / sum(rate(agent_outcome_total[15m])) > 0.01
- alert: DuplicateSideEffects
  expr: sum(increase(refund_duplicates_total[1h])) > 0
- alert: TurnsPerTaskOutlier
  expr: histogram_quantile(0.99, sum(rate(agent_turns_bucket[10m])) by (le)) > 25
- alert: CacheHitRateDrop
  expr: avg(llm_cache_read_tokens / llm_input_tokens_total) < 0.5
```

## 5. Hook de auditoria (Claude Code)

```json
{
  "hooks": {
    "PostToolUse": [
      { "matcher": ".*", "hooks": [{ "type": "command", "command": "node scripts/audit-log.js" }] }
    ]
  }
}
```

## Checklist de produção

- [ ] `trace_id`, `session_id`, `agent_id`, `prompt.version`, `model` em todo span
- [ ] Erro/latência **por tool**
- [ ] Tokens (input/output/cache) e custo por tarefa/tenant
- [ ] Invariantes de outcome verificadas no sistema de registro
- [ ] Eval online amostrado + baseline pré-release (D4)
- [ ] Canary para mudança de prompt/modelo
- [ ] Redaction antes de exportar
- [ ] Alertas em p99 de turns/tool calls (loops) e orçamento

## Armadilhas

- Observar só infraestrutura.
- Confiar no auto-relato do agente.
- Logar args sem redaction.
- Média em vez de p99.

## Ver também

- [3.4](../conteudo/34-instrumentacao-monitoramento.md) · [3.8](../conteudo/38-confiabilidade-producao.md)
