# Claude instruction layers (exam 3.1)

Not all of these live in git. This doc is the study map.

| Layer | Real path | In this repo? | Shared? |
|-------|-----------|---------------|---------|
| Managed (org) | Admin / managed settings | No | Org-wide |
| User | `~/.claude/CLAUDE.md` + `~/.claude/rules/` | No (home) | No — personal |
| Project | `/CLAUDE.md` or `.claude/CLAUDE.md` | Yes | Yes — git |
| Local | `CLAUDE.local.md` | Yes (gitignored) | No — machine |
| Directory | `apps/*/CLAUDE.md` | Yes | Yes if committed |
| Rules | `.claude/rules/` (+ optional `paths:`) | Yes | Yes |
| Imports | `@import` / `@AGENTS.md` | Yes (`docs/`, `AGENTS.md`) | Yes |

## Exam triggers

| Symptom | Fix |
|---------|-----|
| New teammate ignores conventions | Put them in **project** `CLAUDE.md` / rules — not only User |
| Personal language / diff style | User `~/.claude` |
| Branch / staging MCP for today | `CLAUDE.local.md` |
| Billing-only rules | Directory CLAUDE or path rule |
| Must never | Hooks / permissions — not CRITICAL in CLAUDE.md |
