# Acme

@AGENTS.md
@import @docs/coding-standards.md
@import @docs/git-and-pr.md

## Stack

- Node 20, pnpm workspaces
- Apps: `apps/billing`, `apps/web`
- MCP: `.mcp.json` + `mcp/`
- Support agents (API): `agents/`
- Claude Code: `.claude/`

## Security

- Never commit `.env` or secrets
- Issues `PROJ-*` → MCP Jira (not Grep for ticket status)

## Plan mode

- Cross-app changes → plan mode first
- Edits under `apps/billing/pricing/` → plan mode first
