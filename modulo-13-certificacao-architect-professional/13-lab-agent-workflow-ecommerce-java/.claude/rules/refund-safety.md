---
paths:
  - "agent-core/src/main/resources/policy/**"
  - "agent-core/src/main/java/com/acme/lab/hitl/**"
  - "app/src/main/java/com/acme/lab/cli/RefundGateCommand.java"
  - ".claude/hooks/**"
  - ".claude/skills/hitl-refund-gate/**"
---

# Refund safety

- Gate = código (`RefundPolicyService` + `policy/hitl-refund.json`, exposto pelo CLI `--refund-gate-eval`) + hook `pre_refund_gate.mjs`. Nunca só prompt.
- Subagents **não** têm `process_refund`.
- Alto valor: aprovação humana com `amount_cents`, `reason_id` e `currency` idênticos aos args da tool (hash `RefundArgsHasher`), uso único, 24 h.
- Falha fechada: jar ausente, timeout ou exit inesperado bloqueia o refund.
- Mudar `auto_max_cents` exige alterar o JSON de política e os testes de `RefundPolicyServiceTest`, e revisar com o subagent `refund-policy-reviewer`.
