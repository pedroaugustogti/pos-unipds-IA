# Prompt — E2E: compra na loja → e-mail ao suporte → resposta da IA

Cole o bloco abaixo numa sessão nova do Claude Code aberta na pasta do lab 13 (Java).

---

```text
Objetivo: validar o fluxo completo do lab 13 com dados reais, sem inventar nada.
Compra na loja EverShop → e-mail ao suporte@guardiaofamilia.com.br citando o pedido →
pipeline (Cloudflare KV → inbox-producer → Kafka → inbox-consumer → tools MCP) →
resposta ao cliente via send_email. No fim, me entregue um relatório de PASS/FAIL.

Regras (do CLAUDE.md, valem o tempo todo):
- Não leia local/application-secrets.yml nem .env. Não digite senhas nem dados de cartão:
  login e pagamento são feitos por mim no navegador. Se precisar, pare e me peça.
- Nunca invente order_id, customer_id, payment_id ou refund_id. Use só o que aparecer
  na tela da loja, nas tools ou no banco.
- Não execute process_refund nem --refund-gate-approve. Este teste é de leitura + resposta.
- Antes de enviar qualquer e-mail em meu nome, me mostre remetente, destinatário,
  assunto e corpo e espere meu "ok".
- Não cole PII completa no relatório (mascare e-mail, nome e endereço).

## Fase 0 — Pré-checagem, só leitura (pare e me avise se algo falhar)
A stack JÁ ESTÁ NO AR, subida por mim no Eclipse (MCP, inbox-producer, inbox-consumer).
NÃO suba, reinicie nem rode outra instância de nada: sem spring-boot:run, java -jar,
mvn package, docker compose up/restart, npm run dev. Uma 2ª instância concorre no Kafka
(mesmo consumer group), tira os logs do console do Eclipse e invalida o teste.
Todas as requisições vão para os processos já rodando; os logs devem aparecer no Eclipse.
1. Docker (só docker ps): lab-inbox-postgres, lab-inbox-kafka e o Postgres do EverShop (:5441) up?
2. Loja: http://localhost:3001 responde?
3. MCP: http://localhost:8090/mcp responde? Use as tools mcp__ecommerce__* desta sessão,
   que apontam para esse mesmo servidor (as chamadas aparecem no console do Eclipse).
4. inbox-producer e inbox-consumer: confirme que estão vivos sem subir nada — processo Java
   escutando/porta (netstat/jps) e consumer group lab-inbox-triage-java ativo no Kafka
   (kafka-consumer-groups --describe dentro do container lab-inbox-kafka).
5. Se algo estiver fora do ar, NÃO tente subir: me diga qual serviço e eu subo no Eclipse.
6. Registre o horário de início (UTC) — vai filtrar as consultas depois.

## Fase 1 — Compra no navegador (built-in browser)
1. Abra http://localhost:3001. Se pedir login, pare e peça para eu entrar com minha conta.
2. Escolha 1 produto barato em estoque, adicione ao carrinho e siga até o checkout.
3. No pagamento, use só o método de teste/offline da loja (ex.: COD). Se exigir cartão,
   pare e me peça para concluir.
4. Antes de clicar em "Place order"/"Finalizar", me mostre produto, quantidade e total
   e espere meu ok.
5. Na página de sucesso, capture o número do pedido (ORDER_NUMBER) exatamente como exibido.
6. Confirme no banco do EverShop (:5441, tabela "order", coluna order_number) que o pedido
   existe, com grand_total, payment_status e o e-mail do cliente. Guarde como CUSTOMER_EMAIL.
7. Se o lab-email estiver ativo, verifique se saiu o e-mail purchase-confirmation.

## Fase 2 — E-mail ao suporte
1. Rascunhe um e-mail de CUSTOMER_EMAIL (o mesmo e-mail da conta da compra) para
   suporte@guardiaofamilia.com.br:
   Assunto: "[E2E-ORDER] Dúvida sobre o pedido <ORDER_NUMBER>"
   Corpo (PT-BR): pergunta simples sobre status/prazo do pedido <ORDER_NUMBER>.
   Sem pedido de reembolso (para não acionar o gate HITL).
2. Me mostre o rascunho. Eu envio pelo meu cliente de e-mail (ou, se eu autorizar,
   você envia pelo Gmail no navegador). Registre a hora do envio.

## Fase 3 — Acompanhar o pipeline (timeout 10 min, checando a cada ~60 s)
1. KV/producer: o e-mail entrou em ecommerce_inbox.emails? (content contém ORDER_NUMBER,
   created_at > início). Guarde EMAIL_ID. Confirme queued=true e consumed_at preenchido.
2. Kafka: não foi parar em emails.queue.dlq.
3. Timeline: SELECT ts, service, phase, level, duration_ms, payload
   FROM ecommerce_obs.process_events WHERE email_id = '<EMAIL_ID>' ORDER BY ts;
   (só SQL via docker exec psql; não rode o app --inbox-timeline, que sobe outro processo Spring)
   Se precisar do log do consumer/MCP, peça que eu copie o trecho do console do Eclipse.
4. Triagem: linha em ecommerce_inbox.email_triage_runs para EMAIL_ID (intent, status, tools).
5. Status final de emails.status para EMAIL_ID.

## Fase 4 — Validar tools chamadas
Monte a lista ordenada de tools MCP chamadas (de process_events / email_triage_runs /
console do Eclipse que eu colar / data/audit/hooks.jsonl) com os argumentos principais.
Esperado:
- lookup_order com o ORDER_NUMBER real (não outro).
- lookup_customer com CUSTOMER_EMAIL (o From do e-mail).
- verify_payment opcional; se chamado, com o pedido certo.
- send_email exatamente 1 vez (idempotency_key / inbound_message_id ligados ao EMAIL_ID).
- process_refund: NÃO chamado. Se aparecer, é FAIL crítico.
Aponte qualquer tool com argumento inventado, repetida sem motivo ou com erro.

## Fase 5 — Validar o e-mail enviado
1. Pegue o resultado de send_email: provider (cloudflare ou fallback de arquivo),
   template, destinatário, assunto, corpo, outbox_path se houve fallback.
2. Confira em ecommerce_inbox.email_replies (email_id = EMAIL_ID) o conteúdo gravado.
3. Se a resposta chegou na minha caixa, peça que eu confirme (ou leia, se eu autorizar).
4. Checklist da resposta:
   [ ] destinatário = CUSTOMER_EMAIL (não o suporte, não outro)
   [ ] PT-BR, tom de atendimento
   [ ] cita ORDER_NUMBER correto
   [ ] status/valor/produto batem com o banco do EverShop
   [ ] diz o próximo passo
   [ ] sem PII completa (endereço, CPF, cartão) e sem prometer reembolso
   [ ] nenhum dado que não veio das tools

## Relatório final (salve em data/e2e/<data>-<ORDER_NUMBER>.md e me mostre)
- Tabela de fases com PASS/FAIL, horário e evidência (query/arquivo).
- Linha do tempo: compra → e-mail enviado → ingestão → triagem → resposta (latência de cada salto).
- Tools chamadas, em ordem, com args mascarados.
- Corpo do e-mail de resposta (PII mascarada) + checklist.
- Gaps e próximos passos. Se algo falhou, diga onde parou e por quê; não "conserte" dado no banco.
```

---

## O que você (humano) precisa providenciar

| Item | Por quê |
|------|---------|
| Login na loja (localhost:3001) com a conta real | o agente não digita senha |
| Concluir pagamento se a loja pedir cartão | o agente não digita dados financeiros |
| Enviar o e-mail ao suporte (ou autorizar o Gmail no navegador) | envio em seu nome exige sua confirmação |
| MCP, inbox-producer (poll Cloudflare KV) e inbox-consumer (`router`) rodando no Eclipse, com `CLOUDFLARE_API_TOKEN` e `ANTHROPIC_API_KEY` nas Run Configurations | o agente não sobe a stack nem lê segredos |
| Colar trechos do console do Eclipse quando o agente pedir | o log fica só no Eclipse |
| Ok antes de "Finalizar pedido" | compra é ação irreversível |
