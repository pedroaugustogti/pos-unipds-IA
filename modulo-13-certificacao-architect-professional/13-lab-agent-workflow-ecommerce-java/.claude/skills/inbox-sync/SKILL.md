---
name: inbox-sync
description: >
  Sync da inbox para o Postgres e a fila Kafka emails.queue, pelo módulo inbox-producer.
  Use ao ingerir e-mails de suporte no pipeline relacional.
---

# Inbox sync (producer, Java)

Módulo: `inbox-producer` (Spring Boot). Usa `inbox-core` (JPA) e `inbox-obs` (`ecommerce_obs`).

Config: `application*.yml` do módulo. Infra: `infra/docker-compose.yml` (Postgres e Kafka).

## Uma execução

```
mvn-jdk25.cmd -q -pl inbox-producer spring-boot:run -Dspring-boot.run.arguments=--sync
```

Fluxo: buscar e-mail → `INSERT` em `emails` (PENDING) → publicar `{ emailId }` em `emails.queue` → marcar `queued=true`.

## Depois do sync

Suba o consumer com a skill `inbox-consume`. Confirme no log a fase `db_mark_queued`.
