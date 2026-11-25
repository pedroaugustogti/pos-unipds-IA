# ACHADOS (billing race)

- Hot path: `apps/billing/src/refunds.ts` + capture webhook
- Suspect: concurrent refund + capture without idempotency key
- Open: mutex (A) vs outbox queue (B) — forked for comparison
- Do not trust compacted chat for IDs above — use case-facts.md
