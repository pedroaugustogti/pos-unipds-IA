---
description: Gera o comando de aprovação HITL (a aprovação é feita por humano, fora do agente)
argument-hint: ORD-2002
---

O agente **não grava** aprovação. Aprovação de refund acima do limiar é um ato humano.

1. Leia o pedido com `lookup_order` e `verify_payment` (somente leitura) para obter o total e o motivo.
2. Monte para o aprovador o comando abaixo, preenchido com os valores reais. Não rode você mesmo. O aprovador roda no terminal dele:

```
mvn-jdk25.cmd -q -pl app spring-boot:run -Dspring-boot.run.arguments="--refund-gate-approve --order $ARGUMENTS --amount <amount_cents> --reason <reason_id> --approver <nome do aprovador finance_ops> --ttl-hours 24"
```

3. Depois que o humano rodar o comando, a aprovação vale 24 horas, só para estes args, uma vez.
   Então o lead pode chamar `process_refund` com os mesmos `amount_cents`, `reason_id` e `currency`.
