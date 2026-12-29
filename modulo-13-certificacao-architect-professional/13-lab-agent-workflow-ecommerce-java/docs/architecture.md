# Arquitetura — lab 13 (Java)

Detalhes: [MIGRATION-PLAN.md](MIGRATION-PLAN.md) · infra [`infra/`](../infra/README.md) · dados `acme.lab.data-dir`.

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
  JSON outcome + audit (data-dir/audit, ecommerce_obs)
```

## Módulos

| Módulo | Responsabilidade |
|--------|------------------|
| `agent-core` | Tool loop, policy, hooks, HITL, observability |
| `caseflow` | Casos, relatórios |
| `inbox-*` | Producer/consumer Kafka + JPA |
| `mcp-ecommerce-server` | Tools MCP |
| `email-delivery` | Transporte de e-mail compartilhado (Cloudflare + fallback `.eml`); mesma config `acme.email-delivery` para MCP e inbox-consumer |
| `app` | CLI, harness |