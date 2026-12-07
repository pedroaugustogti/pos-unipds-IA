# P0.03 — Observability em escala (**0%**)

> Skill **3.4** · Conteúdo: [`../../03-integration/conteudo/34-instrumentacao-monitoramento.md`](../../03-integration/conteudo/34-instrumentacao-monitoramento.md) · Exemplo: [`../../03-integration/exemplos/observabilidade-agentic-otel.md`](../../03-integration/exemplos/observabilidade-agentic-otel.md)

## Por que zerou

Falhas agentic são **silenciosas** (HTTP 200 + resposta errada). Itens pedem **qual sinal** faltou: trace por tool, outcome metric, eval online, budget de turns — não “subir CPU alert”.

## Cola de decisão

| Falha no cenário | Monitoramento que pega |
|------------------|------------------------|
| Alucinação / resposta plausível errada | Eval online / groundedness amostrado |
| Loop / tool spam | Turns/tarefa, p99 tool calls, budget cap |
| Tool falha e agente “inventa” | Erro **por tool** + `tool_result.is_error` no trace |
| Drift pós-troca de modelo/prompt | Eval contínuo vs baseline + canary |
| Side effect duplicado em retry | Contagem de duplicatas / idempotency key |
| Custo explode | Tokens/tarefa, custo/tenant, cache hit-rate |
| Subagente some e orquestrador segue | Cobertura: subagentes completos vs esperados |
| Só tem uptime/5xx | Lacuna: falta semântica agentic |

## 4 pilares

1. **Traces** — `trace_id` / session / agent / tool spans  
2. **Métricas** — latência/erro por tool e modelo, tokens, turns, custo  
3. **Logs** — estruturados + **redaction**  
4. **Eval online** — amostra de produção vs golden/judge  

## Armadilhas

- Escolher “monitorar CPU/RAM do pod” para falha de qualidade
- Confiar em “status = success” do agente sem outcome de negócio
- Logar args de tool com PII/segredos

## Autoteste

1. Por que 200 OK não basta?
2. Qual métrica para loop infinito?
3. O que muda na instrumentação com multi-agente?

## Ligação

4.5 causa-raiz · 4.1 lacunas de eval · 3.2 redaction · 4.6 custo
