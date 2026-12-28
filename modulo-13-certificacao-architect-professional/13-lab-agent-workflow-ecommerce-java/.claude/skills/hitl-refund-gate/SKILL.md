---
name: hitl-refund-gate
description: >
  Avalia política HITL de refund (auto vs aprovação humana) de forma
  determinística, pelo mesmo código do servidor. Use antes de mcp__ecommerce__process_refund.
---

# HITL refund gate (Java)

Args: `order_id=<ORD> amount_cents=<N> reason_id=<id> currency=BRL`

1. Avalie a política oficial com o jar do app:

```
java -jar app/target/lab-agent-workflow-app-0.1.0-SNAPSHOT-exec.jar --refund-gate-eval "{\"order_id\":\"ORDER\",\"amount_cents\":N,\"reason_id\":\"REASON\",\"currency\":\"BRL\"}"
```

   Exit 0 = pode executar (auto). Exit 2 = HITL. A saída é JSON com a decisão.
   Requer o mesmo ambiente do `spring-boot:run` (Postgres e MCP configurados). Sem ele o comando falha e o gate bloqueia o refund.
2. Se auto → o lead pode chamar `process_refund` (ainda passa por `ask` e pelo hook `pre_refund_gate`).
3. Se HITL → **não** chame a tool até existir `data/approvals/{order_id}.json` válido, criado por humano (ver `/approve-refund`).
4. Nunca "aprovar" só porque o modelo está confiante. O gate é código e arquivo.
