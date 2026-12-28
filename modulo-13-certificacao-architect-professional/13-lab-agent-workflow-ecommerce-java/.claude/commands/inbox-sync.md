---
description: Sync inbox → Postgres → Kafka emails.queue (módulo inbox-producer)
---

Sincronize a inbox pelo módulo `inbox-producer`.

1. Confirme infra: Postgres e Kafka do `infra/docker-compose.yml` healthy.
2. Rode `mvn-jdk25.cmd -q -pl inbox-producer spring-boot:run -Dspring-boot.run.arguments=--sync`.
3. Confirme logs `phase=db_mark_queued`. Se o consumer não estiver no ar, rode `/inbox-consume`.
