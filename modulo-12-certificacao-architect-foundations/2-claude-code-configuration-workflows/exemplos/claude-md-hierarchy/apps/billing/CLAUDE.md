# apps/billing

- Changes under `pricing/` → plan mode before edits
- Tests: `pnpm --filter billing test`
- Auto refund if amount ≤ 100 USD; above → HITL (enforce in host hooks / permissions)
