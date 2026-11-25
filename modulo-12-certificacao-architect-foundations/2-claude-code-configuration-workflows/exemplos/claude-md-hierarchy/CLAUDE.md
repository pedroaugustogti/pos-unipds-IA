# Acme

@AGENTS.md
@import @docs/coding-standards.md
@import @docs/git-and-pr.md
@import @docs/orchestration-coverage-map.md

## Stack

- Node 20, pnpm workspaces
- Apps: `apps/billing`, `apps/web`
- MCP: `.mcp.json` + `mcp/`

## Security

- Never commit `.env` or secrets
- Issues `PROJ-*` → MCP Jira (not Grep for ticket status)

## Plan mode

- Cross-app changes → plan mode first
- Edits under `apps/billing/pricing/` → plan mode first

## Orchestration (lead — before Task)

- Map **all** frentes the user question needs **before** any `Task` / `Agent`
- Spawn only mapped frentes; use skill `subagent-brief` for each prompt
- One resource + one ROLE per Task; no overlapping briefs
- Subagent finishing its brief ≠ full answer if the map had other cells
- Gaps → you (lead) or `AskUser` — never blame the subagent
- Refund money movement stays on lead + HITL gate — not on `billing-triage`
