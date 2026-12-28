---
name: inbox-consume
description: >
  Consome emails.queue: carrega histórico do e-mail, monta TriageBrief focado na
  última mensagem e inicia a triagem. Trata retry e DLQ após maxRetries.
---

# Inbox consume (triage starter, Java)

Módulo: `inbox-consumer` (Spring Boot). Usa `inbox-core`, `caseflow` e `agent-core`.

```
mvn-jdk25.cmd -q -pl inbox-consumer spring-boot:run
```

Modo de triagem: variável `ACME_INBOX_TRIAGE_MODE`
- `lead`: mesmo motor do `--case` (`CaseRunner`).
- `router`: roteador de modelo. Exige a chave da API no ambiente local. O agente nunca lê essa chave.
- `stub`: sem LLM, para smoke test.

Por mensagem:
1. Marcar `consumed_at` e status `IN_PROCESS`.
2. Carregar `emails` e `email_replies`.
3. Gate de prompt injection sobre extract e replies. Se bloquear → `CANCELLED` + brief com `guardrail`.
4. Montar `TriageBrief` com foco na última resposta (senão na inicial).
5. Persistir o run de triagem e as fases em `ecommerce_obs.process_events`.
6. Em falha: retry até `kafka.maxRetries`, depois `emails.queue.dlq` + `CANCELLED`.

Confirme nos logs JSON a fase `triage_brief_ready` com `focus.kind` e `intent`.
