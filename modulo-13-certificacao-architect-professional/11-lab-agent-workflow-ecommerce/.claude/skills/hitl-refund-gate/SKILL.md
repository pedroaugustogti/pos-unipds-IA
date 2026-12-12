---
name: hitl-refund-gate
description: >
  Avalia política HITL de refund (auto vs aprovação humana) de forma
  determinística. Use antes de mcp__ecommerce__process_refund.
---

# HITL refund gate

Args sugeridos: `order_id=<ORD> amount_cents=<N> reason_id=<id>`

1. Avalie a política oficial:

```bash
python .claude/skills/hitl-refund-gate/scripts/eval_policy.py --order-id ORDER --amount-cents N --reason-id REASON
```

2. Se `decision=auto` → lead pode chamar `process_refund` (ainda sujeito a `ask` no Claude Code).
3. Se `decision=hitl` → **não** chame a tool até existir `data/approvals/{order_id}.json` (`/approve-refund`).
4. Nunca “aprovar” só porque o modelo está confiante — gate é código + arquivo.
