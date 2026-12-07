# 3.4 — Lacunas de instrumentação e monitoramento

> **CCAR-P · D3 Integration (21%) · Skill 3.4**
> Fontes: Exam Guide v1.1 · [Claude Code — Monitoring (OpenTelemetry)](https://docs.anthropic.com/en/docs/claude-code/monitoring-usage) · [Anthropic — Usage & Cost Admin API](https://docs.anthropic.com/en/api/usage-cost-api) · [Anthropic — How we built our multi-agent research system](https://www.anthropic.com/engineering/multi-agent-research-system) · [Building effective agents](https://www.anthropic.com/engineering/building-effective-agents) · [OpenTelemetry GenAI semantic conventions](https://opentelemetry.io/docs/specs/semconv/gen-ai/)

## Objetivo

Dada uma arquitetura agentic em escala onde uma **falha passou despercebida** ("silent failure"), identificar a **lacuna de instrumentação** e escolher o monitoramento que a teria detectado.

## Conceitos

### Por que agentes falham em silêncio

Agentes são **não determinísticos**, multi-passo e frequentemente retornam HTTP 200 mesmo quando o resultado está errado. Métricas de infraestrutura (uptime, 5xx, CPU) **não veem** falhas semânticas.

| Tipo de falha | Parece | Monitoramento que pega |
|---------------|--------|------------------------|
| Resposta plausível mas errada (alucinação) | 200 OK | Eval online / amostragem com judge; groundedness |
| Loop infinito / excesso de tool calls | Lento + caro | Métrica: turns/tarefa, p99 de tool calls, budget cap |
| Tool falhando e agente "contornando" | Resposta parcial | Taxa de erro **por tool**; traces com `tool_result.is_error` |
| Drift de qualidade após troca de modelo/prompt | Normal | Eval contínuo vs. baseline; canary |
| Retry duplicando side effect | Nenhum erro | Métrica de duplicatas (mesma idempotency key/valor/cliente) |
| Rate limit/overload mascarado por retry | Latência ↑ | Contagem de 429/529 + retries por request |
| Regressão de retrieval (índice desatualizado) | Respostas "ok" | Recall/MRR em golden set; freshness do índice |
| Custo explodindo | — | Tokens/tarefa, custo/tenant, alertas de orçamento |
| Cache miss após mudança no prompt | Custo/latência ↑ | `cache_read_input_tokens` / hit-rate |
| Sub-agente falha e orquestrador sintetiza sem ele | Resposta incompleta | Cobertura: nº de subagentes que completaram vs. esperados |

### Os 4 pilares de observabilidade agentic

1. **Traces** — árvore por tarefa: request → turns do modelo → tool calls → subagentes. Propagar `trace_id`/`session_id`/`user_id`/`agent_id`.
2. **Métricas** — taxa/latência/erro **por tool e por modelo**, tokens (input/output/cache), custo, turns, retries, escalonamentos humanos.
3. **Logs estruturados** — args e resultados **com redaction** (ver [3.2](./32-authn-authz.md)); stop_reason; versão de prompt/modelo.
4. **Avaliação online** — amostra de produção avaliada por judge/regras (groundedness, formato, política), com alerta em queda.

### O que sempre instrumentar

| Dimensão | Sinal | Alerta típico |
|----------|-------|---------------|
| Qualidade | % tarefas bem-sucedidas (outcome, não "sem erro") | Queda > X pts vs. baseline |
| Confiabilidade | Erro por tool; 429/529; timeouts; retries | Taxa > limiar |
| Efeitos colaterais | Duplicatas, ações irreversíveis, reembolsos/h | Anomalia vs. histórico |
| Latência | p50/p95/p99 TTFT e total, por etapa | SLO burn rate |
| Custo | Tokens/tarefa, $/tenant, cache hit-rate | Orçamento diário |
| Comportamento | Turns por tarefa, tool calls por tarefa, tools nunca usadas | Outliers (loops) |
| Segurança | Tentativas bloqueadas por allowlist/hook, padrões de injection | Pico |
| Humano | Taxa de override/rollback/thumbs-down | Aumento |

### Claude Code / SDK

- Claude Code exporta **OpenTelemetry** (métricas e eventos: tokens, custo, tool decisions, sessões) — habilitar via `CLAUDE_CODE_ENABLE_TELEMETRY=1` e exporters OTLP (ver docs de monitoring).
- **Hooks** (`PreToolUse`, `PostToolUse`, `Stop`) são ponto natural para logging estruturado e checks determinísticos.
- API: campo `usage` (input/output/cache tokens), `stop_reason`, header `request-id` → guardar em todo log para suporte/debug.
- Admin **Usage & Cost API** para agregação organizacional de gasto.

### Escolha do monitor: perguntar "qual sinal teria mudado?"

Receita de análise para o cenário:

1. Qual foi o **efeito** final (duplicata, dado errado, custo, atraso)?
2. Em que **camada** surgiu (modelo, tool, retrieval, wrapper, orquestração)?
3. Qual **métrica/traço** teria divergido antes do dano?
4. O monitor escolhido é **específico** a esse sinal, **acionável** (alerta) e **barato** o bastante para rodar em escala?

## Armadilhas

| Armadilha | Por quê erra |
|-----------|--------------|
| "Monitorar uptime/5xx" | Falhas agentic são semânticas, retornam 200 |
| Logar só o texto final | Sem tool calls/turns não há diagnóstico |
| Monitorar média | Cauda (p99) e outliers escondem loops/custos |
| Revisão humana de 100% das saídas | Não escala; usar amostragem + eval online |
| Alerta sem baseline | Ruído; precisa de referência pré-release |
| Logar args sem redaction | Cria vazamento de PII/segredo (3.2) |
| Métrica de custo sem métrica de qualidade | Otimiza para barato e quebra silenciosamente |
| Confiar no "self-report" do agente de que deu certo | Verificar efeito no sistema de registro |

## Exemplo corporativo

**Logística — agente de reagendamento de entregas (200k tarefas/dia):**

- *Incidente:* após atualização de prompt, o agente passou a confirmar reagendamentos sem chamar `update_delivery` (falha de tool tratada como sucesso). 3 dias até reclamação de clientes. Dashboards mostravam 100% uptime, latência estável.
- *Lacuna:* sem métrica de **outcome verificado** e sem taxa de erro **por tool**; traces não eram retidos.
- *Monitor que teria detectado:* (a) razão `reagendamentos_confirmados_ao_cliente / update_delivery_sucesso` (invariante → deve ≈ 1); (b) taxa de erro por tool com alerta; (c) eval online amostrando 1% com checagem determinística no sistema de entregas; (d) canary + comparação com baseline no deploy do prompt.

```ts
// Instrumentação mínima de tool call com OpenTelemetry
import { trace, SpanStatusCode } from "@opentelemetry/api";
const tracer = trace.getTracer("agent");

export async function instrumentedTool<T>(name: string, args: unknown, fn: () => Promise<T>) {
  return tracer.startActiveSpan(`tool.${name}`, async (span) => {
    span.setAttributes({ "tool.name": name, "agent.id": AGENT_ID, "session.id": SESSION_ID });
    try {
      const out = await fn();
      span.setAttribute("tool.outcome", "ok");
      return out;
    } catch (e) {
      span.setAttribute("tool.outcome", "error");
      span.setStatus({ code: SpanStatusCode.ERROR, message: String(e) });
      throw e;
    } finally { span.end(); }
  });
}
```

Exemplo completo: [`exemplos/observabilidade-agentic-otel.md`](../exemplos/observabilidade-agentic-otel.md).

## Checklist

- [ ] Explico por que "200 OK" não implica sucesso em agentes
- [ ] Listo ≥ 8 sinais agentic e o monitor de cada
- [ ] Dado um incidente, aponto a lacuna e o monitor específico
- [ ] Sei distinguir métrica de infra × outcome × eval online
- [ ] Incluo redaction na instrumentação

## Ver também

- [3.8 Confiabilidade](./38-confiabilidade-producao.md) · [3.2 AuthN/AuthZ](./32-authn-authz.md)
- Evals: [D4 — Evaluation, Testing & Optimization](../../04-evaluation-testing-optimization/)
- [ESTUDO.md](./ESTUDO.md)
- Exemplo: [observabilidade-agentic-otel.md](../exemplos/observabilidade-agentic-otel.md)
- Guia PT: [Exam Guide](../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
