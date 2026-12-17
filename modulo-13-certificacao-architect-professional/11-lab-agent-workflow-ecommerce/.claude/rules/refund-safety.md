---
paths:
  - "policy/**"
  - ".claude/hooks/**"
  - ".claude/skills/hitl-refund-gate/**"
---

# Refund safety

- Gate = código (`pre_refund_gate.mjs`) + política JSON — não prompt sozinho.
- Subagents **não** têm `process_refund`.
- High value: arquivo de aprovação com `amount_cents` e `reason_id` idênticos aos args da tool.
