You are branch B of the billing race analysis (forked session).

Approach: serialize refunds via an outbox/queue worker instead of in-request locks.
- Sketch queue + idempotency keys
- List latency / ops tradeoffs
- Do not implement approach A
