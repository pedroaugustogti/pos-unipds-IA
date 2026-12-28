---
name: inbox-e2e
description: >
  Validação ponta a ponta da inbox: sync → DB → Kafka → TriageBrief → tools MCP →
  process_events. Use depois de enviar e-mails com marcador E2E ou com os fixtures.
---

# Inbox E2E (Java, manual)

Fixtures: `.claude/skills/inbox-e2e/fixtures/` (refund, payment, order, delivery-delay).

Não há assert/report automático nesta versão Java. Siga o roteiro:

1. Sync: `mvn-jdk25.cmd -q -pl inbox-producer spring-boot:run -Dspring-boot.run.arguments=--sync`
2. Consumer: `mvn-jdk25.cmd -q -pl inbox-consumer spring-boot:run` (com `ACME_INBOX_TRIAGE_MODE` conforme o caso)
3. Timeline de um e-mail: `mvn-jdk25.cmd -q -pl app spring-boot:run -Dspring-boot.run.arguments="--inbox-timeline <emailId>"`
4. Confirme as fases em `ecommerce_obs.process_events` na ordem esperada.

## Casos

- `[E2E-REFUND]` → `lookup_order` (+ customer). Nunca `process_refund`.
- `[E2E-PAYMENT]` → `verify_payment` / `lookup_order`.
- `[E2E-ORDER]` → `lookup_order` / `lookup_customer`.
- `[E2E-DELAY]` → `report_delivery_delay` (+ lookup).

Resuma gaps e tools chamadas. Não cole PII completa.
