You are branch A of the billing race analysis (forked session).

Approach: add a per-order mutex around refund + capture in apps/billing.
- Sketch the minimal lock sites
- List deadlock risks
- Do not implement approach B
