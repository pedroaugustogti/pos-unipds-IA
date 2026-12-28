---
description: Sobe o consumer Kafka que inicia triagem com TriageBrief (módulo inbox-consumer)
---

Inicie o consumer da fila `emails.queue`.

1. Confirme infra: Postgres e Kafka healthy.
2. Rode `mvn-jdk25.cmd -q -pl inbox-consumer spring-boot:run` em terminal dedicado.
3. Confirme logs JSON `phase=triage_brief_ready` com `focus.kind` e `intent`.
4. Handoff: `/resolve-case` ou subagent `email-triage` usando o `emailId` do brief.
