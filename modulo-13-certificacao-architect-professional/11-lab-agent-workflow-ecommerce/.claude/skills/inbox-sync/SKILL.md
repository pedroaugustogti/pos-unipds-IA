---
name: inbox-sync
description: >
  Sync inbox (Cloudflare KV or local --fs) → Postgres emails → Kafka emails.queue.
  Use when ingesting suporte@ mail into the relational pipeline.
---

# Inbox sync (producer)

App: `apps/inbox-pipeline` (SOLID use-case `SyncAndEnqueueEmail`).

Config: `config/inbox-poll.json` + `config/infra.json`

## One-shot

```bash
npm run inbox:sync          # Cloudflare KV
npm run inbox:sync -- --fs  # data/inbox/*.eml (lab/smoke)
```

Flow: fetch → `INSERT emails` (PENDING) → publish `{ emailId }` → `queued=true`.

## Poll

```bash
npm run inbox:poll
npm run inbox:poll -- --fs
```

## After sync

Run consumer: `npm run inbox:consume` (Skill `inbox-consume`).
