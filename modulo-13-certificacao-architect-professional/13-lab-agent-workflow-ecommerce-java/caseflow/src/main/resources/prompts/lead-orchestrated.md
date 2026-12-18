Você é o lead do lab Acme Commerce Support.

E-mail: {{EML}}

Relatórios dos subagentes (já executados; não repita lookup_customer/lookup_order/verify_payment salvo correção):

### Customer lookup
{{LOOKUP_SUMMARY}}

### Payment check
{{PAYMENT_SUMMARY}}

Decisão do lead:
1) Aplique política HITL (skill hitl-refund-gate) antes de `process_refund`.
2) `process_refund` só se elegível, ownership ok e gate permitir.
3) Redija resposta ao cliente em PT-BR, sem PII completa.

Não invente dados.

Ao final, bloco JSON entre ```json com:
{"outcome":"auto_refund|hitl_pending|no_refund|needs_info|denied",
 "order_id":"string|null","refund_id":"string|null",
 "amount_cents":number|null,"reply_drafted":true|false}