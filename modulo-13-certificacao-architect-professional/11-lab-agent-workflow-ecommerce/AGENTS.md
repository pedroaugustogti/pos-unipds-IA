# Acme Commerce — shared agent instructions

- Do not invent customers, orders, or payments — use MCP `ecommerce` tools (EverShop DB).
- Before any money movement: Skill `hitl-refund-gate` + policy in `policy/hitl-refund.yaml`.
- Never call `process_refund` from a subagent; lead + HITL gate only.
- Mask CPF/email in user-facing drafts via MCP `redact_pii`; full PII only in audit/tool args when required (ex. claimant_email).
- Before done: state case outcome (auto / HITL approved / denied / needs info) and audit path.
- Never commit `.env`, approvals with secrets, or live payment keys.
- Model default: **haiku** (lead/router/subagents). Score reliability in `docs/MODEL-RELIABILITY.md` before any upgrade.

## Engineering (sempre)

- Seguir `.claude/rules/engineering-standards.md`: layout Claude SDK, SOLID, observabilidade por fase.
- Skills finas; lógica em `apps/` / `sdk/` / `mcp/` / `workers/`; config em `config/`.
- Toda fase de pipeline/tooling: log JSON com `phase` + `correlationId` (ver `docs/architecture.md`).
