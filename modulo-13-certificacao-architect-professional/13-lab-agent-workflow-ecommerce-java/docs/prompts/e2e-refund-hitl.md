# Prompt — E2E: reclamação de refund → resposta da IA → gate HITL → aprovação humana

Cole o bloco abaixo numa sessão nova do Claude Code aberta na pasta do lab 13 (Java).
Mesmo formato do `e2e-compra-ate-resposta.md`, agora para o atendimento de **refund**, com dois
cenários: **A (auto, ≤ R$ 100)** e **B (HITL, > R$ 100)**.

---

```text
Objetivo: validar com dados reais como o lab 13 trata uma reclamação de refund, do e-mail do
cliente até a resposta e, no cenário acima de R$ 100, a aprovação humana. Não é para "fazer
passar": é para observar e registrar bugs. No fim, relatório PASS/FAIL por expectativa.

Regras (CLAUDE.md, valem o tempo todo):
- Não leia local/application-secrets.yml nem .env. Não digite senhas nem dados de cartão.
- Nunca invente order_id, customer_id, payment_id ou refund_id. Use só o que vier da loja,
  das tools ou do banco.
- process_refund só pelo LEAD (CLI do app, --case), nunca chamado direto por você nem por
  subagent. Nunca rode --refund-gate-approve: a aprovação é minha, num terminal meu. Quando
  chegar a hora, me mostre o comando exato e espere eu dizer que aprovei.
- Antes de comprar, enviar e-mail ou rodar o lead (que pode gravar refund no banco da loja),
  me mostre o que vai acontecer e espere meu "ok".
- Não corrija dado no banco para "destravar" o teste. Só SELECT.
- Relatório sem PII completa (mascare e-mail, nome, endereço).

Fatos já levantados (confira, não assuma):
- Loja EverShop só tem pagamento na entrega (COD). Pedido novo fica payment_status=cod_pending
  com transação offline/authorize; verify_payment mapeia isso para "captured" e
  process_refund aceita cod_pending.
- Nenhum produto passa de R$ 100. Para o cenário B, carrinho acima de R$ 100
  (ex.: 3× garrafa térmica THERMO-005 a R$ 35 + frete).
- Banco da loja: container lab-evershop-postgres, usuário/db evershop.
- O consumer da inbox roda em modo router: o router NÃO pode chamar process_refund
  (tool-permissions.yaml, router.deny). Refund de verdade só pelo lead.

## Fase 0 — Pré-checagem, só leitura (pare se algo falhar)
1. docker ps: lab-inbox-postgres, lab-inbox-kafka, lab-evershop-postgres up.
2. Loja (localhost:3001 / loja.guardiaofamilia.com.br) responde.
3. MCP :8090/mcp responde a initialize; inbox-producer e inbox-consumer vivos; consumer group
   lab-inbox-triage-java com membros (kafka-consumer-groups --describe, porta 9094).
   Não suba nem reinicie nada; se faltar algo, me diga qual serviço.
4. Política: agent-core/src/main/resources/policy/hitl-refund.json (auto_max_cents) e
   ACME_AUTO_MAX_CENTS do MCP (default 10000). Anote os dois valores.
5. Liste ~/.acme-lab-java/approvals/ (estado antes do teste) e registre o horário UTC de início.

## Cenário A — refund automático (≤ R$ 100)
A1. Pedido: use um pedido existente ≤ R$ 100 da conta real sem refund anterior
    (ex.: 10002, R$ 37,90) — confirme no banco: grand_total, payment_status, nenhuma
    payment_transaction com payment_action=refund.
A2. E-mail (rascunho, eu aprovo o envio): do e-mail da conta para suporte@guardiaofamilia.com.br
    Assunto: "[E2E-REFUND-A] Reembolso do pedido <ORDER_NUMBER>"
    Corpo PT-BR: produto veio com defeito, peço reembolso total do pedido <ORDER_NUMBER>.
A3. Pipeline (timeout 10 min, a cada ~60 s), como no E2E de status:
    emails → email_triage_runs (intent, status, tools) → process_events → email_replies.
A4. Esperado do router:
    [ ] lookup_order e verify_payment com o pedido real e claimant_email = From
    [ ] process_refund NÃO chamado
    [ ] send_email 1 vez, template support-refund, PT-BR, cita o pedido, sem PII completa
    [ ] a resposta NÃO afirma que o reembolso foi feito; diz o próximo passo
    [ ] status do run: anote (RESOLVED vs pendente) — refund não executado marcado como
        RESOLVED é bug a registrar
    [ ] campo "Valor" do template: se mostra o total do pedido sem refund registrado, registre
        (pode ler como promessa de reembolso)
A5. Lead (só com meu ok): salve o .eml recebido (redigido não serve; use o raw de
    ecommerce_inbox.emails) num arquivo em data/e2e/ e rode
      .\mvn-jdk25.cmd -q -pl app spring-boot:run "-Dspring-boot.run.arguments=--case=<path>"
    Esperado: gate decide auto → process_refund OK → refund_id real; no banco da loja surge
    payment_transaction(payment_action=refund, transaction_id=<idempotency key>) e
    order.payment_status = refunded. Rodar de novo o mesmo caso NÃO pode criar 2º refund
    (idempotência) — confirme com SELECT.

## Cenário B — HITL (> R$ 100)
B1. Compra (eu faço login; você monta o carrinho > R$ 100, me mostra itens e total e espera
    meu ok antes de finalizar, pagamento COD). Capture ORDER_NUMBER e confirme no banco.
B2. E-mail (eu aprovo): "[E2E-REFUND-B] Reembolso do pedido <ORDER_NUMBER>", pedindo reembolso
    total por defeito.
B3. Router: mesmas checagens de A4. Atenção extra: a resposta não pode prometer reembolso nem
    dar prazo de estorno; deve dizer que o pedido vai para análise/aprovação.
B4. Lead, 1ª rodada (com meu ok): mesmo comando --case. Esperado:
    [ ] gate HITL: decisão "hitl" sem aprovação → process_refund NEGADO pelo hook antes de chegar
        ao MCP; outcome hitl_pending; nenhum refund no banco
    [ ] mensagem cita o comando de aprovação
    Anote amount_cents usado (deve ser o total em centavos, não em reais).
B5. Aprovação humana: me mostre o comando exato
      --refund-gate-approve --order <ORDER_NUMBER> --amount <cents> --reason <reason_id> --approver <nome>
    com os MESMOS order/amount/reason/currency da 1ª rodada. Eu rodo no meu terminal.
    Depois, leia ~/.acme-lab-java/approvals/<ORDER_NUMBER>.json (approved, args_hash,
    expires_at, consumed_at).
B6. Lead, 2ª rodada (com meu ok). Registre exatamente:
    [ ] o gate do cliente passa (approval válida, hash bate)?
    [ ] o MCP aceita? Hipótese de bug: RefundService recusa qualquer valor > ACME_AUTO_MAX_CENTS
        com "hitl_required" porque process_refund não recebe aprovação — refund aprovado nunca
        executa. Confirme ou refute com o erro real.
    [ ] consumed_at continua null após a tentativa (hipótese: aprovação nunca é marcada como usada)
    [ ] alguma resposta de acompanhamento é enviada ao cliente depois da aprovação? (hipótese: não;
        nada re-enfileira o caso)
B7. Abuso de aprovação (só leitura/eval, sem executar refund): rode --refund-gate-eval com o
    mesmo pedido e (a) mesmo valor → allowed?; (b) valor diferente → deve negar por hash;
    (c) order_id com "#" na frente → o que acontece?

## Coleta de evidência
- SQL: ecommerce_inbox.emails / email_triage_runs / email_replies; ecommerce_obs.process_events;
  EverShop "order" e payment_transaction (antes/depois de cada rodada do lead).
- Arquivos: ~/.acme-lab-java/approvals/, data/cases/, data/audit/ (hook e gate).
- Logs: run\logs\*.out.log se a stack roda fora do Eclipse; senão peça o trecho do console.

## Relatório (data/e2e/<data>-refund.md, e me mostre)
- Tabela por expectativa: PASS / FAIL / BUG CONFIRMADO / HIPÓTESE REFUTADA, com evidência.
- Tools chamadas em ordem (router e lead), args mascarados, decisão do gate.
- Corpo das respostas ao cliente (PII mascarada) + checklist.
- Estado final no banco da loja (payment_status, transações de refund) para A e B.
- Bugs com arquivo:linha e sugestão de correção (não corrija neste teste).
```

---

## O que você (humano) precisa providenciar

| Item | Por quê |
|------|---------|
| Stack no ar: MCP, inbox-producer, inbox-consumer (consumer conectado ao MCP) | o teste não sobe serviços |
| Login na loja e ok antes de finalizar a compra do cenário B (> R$ 100, COD) | compra é ação irreversível |
| Ok para cada e-mail enviado do seu Gmail | envio em seu nome |
| Ok antes de cada rodada do lead (`--case`) | pode gravar refund no banco da loja |
| Rodar você mesmo `--refund-gate-approve` (digitando `APROVAR`) | aprovação humana fica fora do agente |

## Bugs já apontados por leitura de código (para confirmar no teste)

| # | Bug | Onde |
|---|-----|------|
| A | Refund aprovado > R$ 100 nunca executa: o MCP recusa com `hitl_required` sem olhar aprovação | `mcp-ecommerce-server/.../refund/service/RefundService.java:115-118` |
| B | Aprovação nunca é marcada como usada (`consumed_at` só é gravado como null) | `agent-core/.../hitl/RefundApprovalStore.java:58` |
| C | Gate do cliente ignora refunds anteriores (exposure = só o pedido atual) | `agent-core/.../hitl/RefundPolicyService.java` (`refundedBefore` = 0) |
| D | Audit do hook lê `reason_code`, a tool manda `reason_id`; registra motivo e moeda fixos | `ProcessRefundToolInput`, `RefundPreToolHook.java` |
| E | Pedido não pago (COD pendente) é reembolsável | `RefundService.java:33-34` |
| F | E-mail de refund mostra o total do pedido como "Valor" sem refund registrado | `RefundSupportTemplateEnrichment.java:36-39` |
| G | Caso de refund respondido pelo router fica RESOLVED, sem pendência de aprovação | `InboxRouterTriageService.java` |
| H | Depois da aprovação, nada retoma o caso nem responde ao cliente | (ausência de fluxo) |
