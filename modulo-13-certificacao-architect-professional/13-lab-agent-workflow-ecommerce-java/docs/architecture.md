# Arquitetura — lab 13 (Java)

Espelho do fluxo do lab 11; detalhes de migração em [MIGRATION-PLAN.md](MIGRATION-PLAN.md).

```text
  .eml + lead.md
        │
        ▼
  CaseRunner (Spring AI ChatClient)
        │  loop manual ToolCallingManager
        ▼
  MCP stdio ──▶ node ecommerce-server.mjs (lab 11)
        │
        ▼
  EverShop / Postgres (via MCP)
        │
        ▼
  RefundGateService (HITL) ──▶ nega process_refund se dry-run / sem aprovação
        │
        ▼
  LeadResultParser ──▶ JSON outcome (paridade run-case.ts)
```

## Camadas

| Pacote | Responsabilidade |
|--------|-------------------|
| `caseflow` | Runner de caso, parser JSON |
| `hitl` | Política de refund |
| `config` | ChatClient, MCP, properties |
| `inbox` | (fase 3) pipeline Kafka |
| `observability` | (fase 2) logs estruturados |
| `eval` | (fase 5) harness de acerto |