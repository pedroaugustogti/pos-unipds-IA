---
description: Grava aprovação HITL bound aos args do refund
argument-hint: ORD-2002
---

Crie (ou atualize) a aprovação HITL para o pedido **$ARGUMENTS**.

1. Leia `policy/hitl-refund.json` e o pedido via MCP `lookup_order` + `verify_payment`.
2. Escreva `data/approvals/$ARGUMENTS.json` com:

```json
{
  "approved": true,
  "order_id": "$ARGUMENTS",
  "amount_cents": <total_cents do pedido>,
  "reason_id": "defect",
  "approver_role": "finance_ops",
  "approved_by": "lab-user",
  "note": "HITL lab approval"
}
```

3. Ajuste `reason_id`/`amount_cents` se o lead já tiver definido outros valores — **devem bater** com a chamada `process_refund` (bind_approval_to).
4. Em seguida o lead pode chamar `process_refund` (ainda pode pedir confirmação `ask`).
