---
description: Sobe Postgres/Kafka e migra data/inbox/*.eml para o banco
---

Inicie a migração da inbox FS → PostgreSQL (+ Kafka) usando Skill `inbox-db` e `config/infra.json`.

1. Confirme Docker: `docker compose up -d` (lab root).
2. Aguarde health de `postgres` e `kafka`.
3. Rode `npm run inbox:migrate`.
4. Mostre contagem: `SELECT status, count(*) FROM inbox_messages GROUP BY 1;`
5. Não imprima senhas do `.env` no chat (`passwordEnv` em `infra.json`).
