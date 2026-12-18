# ADR-006 — Spike `cache_control` (prompt caching)

**Status:** Proposto (spike)

## Contexto

Epic D.5 — Spring AI pode não expor metadata completa de cache (`cache_read_input_tokens`, `cache_creation_input_tokens`). O lab já grava usage via `TurnUsageCollector` quando disponível.

## Decisão (spike)

1. POC com `anthropic-java` para system prompt estável com `cache_control` em um turno isolado.
2. Se ganho confirmado, encapsular em `com.acme.lab.observability.llm.CacheControlPolicy` e opt-in via `acme.lab.cache-control-enabled`.
3. Sem mudança default no `ToolLoopEngine` até testes live compararem custo.

## Consequências

- Runner headless e router inbox podem compartilhar policy.
- Fallback: usage parcial permanece aceitável para harness.