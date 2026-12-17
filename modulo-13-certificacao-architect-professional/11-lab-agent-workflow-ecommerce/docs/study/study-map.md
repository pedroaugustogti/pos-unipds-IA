# Mapa prova CCAR-P ↔ lab

| Domínio / skill | Onde praticar |
|-----------------|---------------|
| D1 orquestrador × subagente | `CLAUDE.md`, `.claude/agents/*`, `/resolve-case` |
| D1 superfície / runtime | Claude Code CLI vs `sdk/src/run-case.ts` |
| D3 least privilege tools | `settings.json` allow/ask/deny; subagents sem `process_refund` |
| D3 MCP | `.mcp.json`, `mcp/ecommerce-server.mjs` |
| D3 idempotência | `process_refund` + chave em `data/store.json` → `refunds` |
| D5 HITL | `policy/hitl-refund.yaml`, Skill `hitl-refund-gate`, `pre_refund_gate.mjs`, `sdk/src/hitl.ts` |
| D5 guardrail determinístico | hooks PreToolUse exit 2 (não “pedir cuidado” no prompt) |
| D7 packaging / Skills | `.claude/skills/*/SKILL.md` + scripts versionados |
| D7 hooks | Pre/PostToolUse em settings + SDK `hooks` |
| D7 permissions | `ask` em refund; `disableBypassPermissionsMode` |

## Casos de estudo

| Inbox | Esperado |
|-------|----------|
| `01-refund-request.eml` | Auto refund (8900 ≤ 10000) |
| `02-refund-high-value.eml` | HITL (45900 > 10000) → `/approve-refund ORD-2002` |
| `03-payment-issue.eml` | Sem refund; explicar payment failed |
