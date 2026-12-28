---
name: inbox-db
description: >
  Sobe o Postgres e o Kafka do lab e verifica o schema da inbox. Use ao iniciar
  o pipeline relacional ou ao checar a infra local.
---

# Inbox DB (infra, Java)

Infra: `infra/docker-compose.yml`. Schema: `infra/db/` (aplicado no Postgres do lab).

```
docker compose -f infra/docker-compose.yml up -d
docker compose -f infra/docker-compose.yml ps
```

Confirme Postgres e Kafka `healthy` antes de rodar `inbox-sync` ou `inbox-consume`.

Tópicos e tabelas são os do módulo `inbox-core` (`docs/INBOX-JPA-SCHEMA.md`). Não há migrador FS→Postgres nesta versão Java: a ingestão passa pelo `inbox-producer --sync`. Não imprima senhas nem variáveis de ambiente de conexão no chat.
