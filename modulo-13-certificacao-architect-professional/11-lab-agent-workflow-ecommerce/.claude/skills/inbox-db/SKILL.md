---
name: inbox-db
description: >
  Migrate data/inbox/*.eml into PostgreSQL and publish Kafka ingested events.
  Use when starting relational inbox migration, seeding DB from fixtures,
  or verifying Docker Postgres/Kafka lab infra.
---

# Inbox DB migration

Config: `config/infra.json` (Postgres, Kafka brokers/topics, inbox path).

## Infra

```bash
docker compose up -d
docker compose ps
```

Schema auto-applies from `db/init/001_inbox.sql` on first Postgres boot.

## Migrate FS → Postgres (+ Kafka)

```bash
npm run inbox:migrate
```

Idempotent when `migrate.skipExisting=true` (match `source_filename` / `message_id`).

## Topics

- `inbox.emails.ingested` — new message row
- `inbox.emails.status` — reserved for status updates
