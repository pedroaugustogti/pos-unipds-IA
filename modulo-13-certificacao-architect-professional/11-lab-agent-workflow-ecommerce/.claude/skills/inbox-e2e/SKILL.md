---
name: inbox-e2e
description: >
  End-to-end validation of suporte@ inbox pipeline: sync → DB → Kafka →
  TriageBrief → model router (MCP tools) → process_events report.
  Use after sending E2E-tagged emails or with fixtures.
---

# Inbox E2E

Config: `config/test/e2e.json` · fixtures: `.claude/skills/inbox-e2e/fixtures/`

## After emails sent (manual/browser)

```bash
# runId = same E2E_RUN marker in bodies
npm run inbox:sync
npm run inbox:consume          # needs ANTHROPIC_API_KEY
npm run inbox:e2e:assert -- <runId>
npm run inbox:e2e:report -- <runId>
```

## Cases

- `[E2E-REFUND]` → lookup_order (+ customer); no process_refund
- `[E2E-PAYMENT]` → verify_payment / lookup_order
- `[E2E-ORDER]` → lookup_order / lookup_customer
- `[E2E-DELAY]` → report_delivery_delay (+ lookup_order / customer)

```bash
npm run inbox:e2e:assert -- <runId> --case E2E-DELAY
```

