# Arquitetura — lab 13 (Java)

Detalhes: [MIGRATION-PLAN.md](MIGRATION-PLAN.md) · dados em [`lab/`](../lab/README.md).

```text
  .eml + prompts (classpath)
        │
        ▼
  CaseRunner / InboxRouterTriage (Spring AI)
        │  ToolLoopEngine + hooks
        ▼
  MCP HTTP :8090 ──▶ lab-ecommerce-mcp-server (EcommerceMcpTools)
        │
        ▼
  EverShop :5441 (opcional) + Postgres inbox :5440
        │
        ▼
  RefundGateService (HITL)
        │
        ▼
  JSON outcome + audit (lab/data/audit, ecommerce_obs)
```

## Módulos

| Módulo | Responsabilidade |
|--------|------------------|
| `agent-core` | Tool loop, policy, hooks, HITL, observability |
| `caseflow` | Casos, relatórios |
| `inbox-*` | Producer/consumer Kafka + JPA |
| `mcp-ecommerce-server` | Tools MCP |
| `app` | CLI, harness |