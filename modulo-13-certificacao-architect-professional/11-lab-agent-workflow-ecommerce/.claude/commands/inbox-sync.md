---
description: Sync inbox → Postgres → Kafka emails.queue
argument-hint: "[once|poll] [--fs]"
---

Sincronize a inbox usando Skill `inbox-sync` (`apps/inbox-pipeline`).

Args: **$ARGUMENTS** (default `once`)

1. `once` / vazio → `npm run inbox:sync` (add `-- --fs` se lab local)
2. `poll` → `npm run inbox:poll`
3. Confirme logs `phase=db_mark_queued` e rode `/inbox-consume` se o consumer não estiver up.
