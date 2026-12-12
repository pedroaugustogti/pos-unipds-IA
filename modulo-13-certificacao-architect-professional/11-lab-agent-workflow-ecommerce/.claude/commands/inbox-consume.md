---
description: Sobe o consumer Kafka que inicia triagem com TriageBrief
---

Inicie o consumer da fila `emails.queue` (Skill `inbox-consume`).

1. Confirme infra: `npm run infra:ps` (Postgres + Kafka healthy).
2. Rode `npm run inbox:consume` em terminal dedicado.
3. Confirme logs JSON `phase=triage_brief_ready` com `focus.kind` e `intent`.
4. Handoff: `/resolve-case` ou Agent `email-triage` usando `emailId` do brief.
