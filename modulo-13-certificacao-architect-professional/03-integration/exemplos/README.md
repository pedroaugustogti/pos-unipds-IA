# Exemplos — 03-integration

Casos corporativos e código de apoio ao Domínio 3 (Integration, 21%).

| Arquivo | Skill | O quê |
|---------|:-----:|-------|
| [mcp-least-privilege-server.md](./mcp-least-privilege-server.md) | 3.1 · 3.2 | Servidor MCP com allowlist de tools, schema estrito, permissões no host, hook e credencial read-only |
| [observabilidade-agentic-otel.md](./observabilidade-agentic-otel.md) | 3.4 | Traces/métricas OTel por tool, invariantes de outcome, alertas, hook de auditoria |
| [rag-contextual-retrieval.md](./rag-contextual-retrieval.md) | 3.5 | Índice híbrido (dense + BM25 + RRF + rerank) com Contextual Retrieval, filtros e fallback |
| [retrieval-decision-matrix.md](./retrieval-decision-matrix.md) | 3.5 | 12 casos: full context × RAG × agentic × tools; roteador |
| [connection-mechanism-decision.md](./connection-mechanism-decision.md) | 3.6 | 10 casos MCP × API/CLI × A2A; contrato de handoff |
| [progressive-discovery-skill.md](./progressive-discovery-skill.md) | 3.7 | Skill em 3 níveis, tool search, code execution com MCP |
| [idempotency-payments.md](./idempotency-payments.md) | 3.8 | Caso reembolsos duplicados (Amostra 2): linha do tempo, SQL, testes |
| [idempotency-payments.ts](./idempotency-payments.ts) | 3.8 | TypeScript: idempotency key, store atômico, retry com jitter |
| [resilience-retry-fallback.ts](./resilience-retry-fallback.ts) | 3.8 | TypeScript: backoff, retry-after, semáforo, circuit breaker, fallback, Batch |

## Cobertura por objetivo

| Obj | Exemplos |
|-----|----------|
| 3.1 Least-privilege | mcp-least-privilege-server |
| 3.2 AuthN/AuthZ | mcp-least-privilege-server |
| 3.3 Restrição de desempenho | resilience-retry-fallback (Batch × interativo); ver [33](../conteudo/33-restricao-desempenho.md) |
| 3.4 Instrumentação | observabilidade-agentic-otel |
| 3.5 Retrieval | rag-contextual-retrieval · retrieval-decision-matrix |
| 3.6 Conexão | connection-mechanism-decision |
| 3.7 Descoberta progressiva | progressive-discovery-skill |
| 3.8 Confiabilidade | idempotency-payments (.md/.ts) · resilience-retry-fallback |

## Notas

- Trechos TypeScript são **didáticos**: interfaces (`db`, `vectorIndex`, `payments`) são stubs a plugar. Confirme nomes de modelos/versões de API na documentação atual.
- Foundations (loops, tools, Claude Code básico): [modulo-12](../../../modulo-12-certificacao-architect-foundations/).
- Notas teóricas: [conteudo/ESTUDO.md](../conteudo/ESTUDO.md).
