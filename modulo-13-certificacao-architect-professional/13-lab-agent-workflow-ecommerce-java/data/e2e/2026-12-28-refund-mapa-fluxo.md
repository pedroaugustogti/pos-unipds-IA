# Mapa do fluxo de refund — coerência, gaps e bugs (2026-12-28)

Análise estática do código (estado atual, sem commit), feita antes da execução real.
Pedido de teste já criado para o cenário HITL: **#10003**, R$ 124,90 (12490 centavos), COD,
`payment_status=cod_pending`, transação `authorize` 124,90. Fase dinâmica (e-mail real) pendente.

Legenda: **[C]** confirmado lendo o código · **[H]** hipótese a confirmar na execução.

## 1. Fluxo como está hoje

| # | Etapa | Quem | O que acontece | Arquivo |
|---|-------|------|----------------|---------|
| 1 | E-mail chega | Cloudflare Worker → KV | grava o .eml | — |
| 2 | Ingestão | inbox-producer | KV → `emails` → (commit) → Kafka `emails.queue` → `queued` | `SyncAndEnqueueService` |
| 3 | Intent | inbox-core (heurística) | contém "reembolso/refund/estorno" → `refund` (antes de "entrega", "pagamento", "defeito") | `TriageBriefBuilder.java:126-144` |
| 4 | Triagem | inbox-consumer, **modo `router` (default)** | Haiku com tools de leitura + `send_email`; `process_refund` **negado** | `tool-permissions.yaml` (router.deny), `router-system.md:20` |
| 5 | Resposta | router → `send_email` `support-refund` | template diz "em análise"; campo **Valor = total do pedido** se nada foi reembolsado | `RefundSupportTemplateEnrichment.java:36-39` |
| 6 | Status | consumer | `RESOLVED` se `send_email` ok **ou** o modelo disse `resolved: yes` | `InboxRouterTriageService.java:121-129` |
| 7 | Refund de fato | **ninguém, no default** | só o lead (`app --case` ou consumer em `ACME_INBOX_TRIAGE_MODE=lead`) chama `process_refund` | `lead.md` passo 3 |
| 8 | Gate do cliente | lead → `RefundPreToolHook` | avalia política: ≤ 10000 auto; > 10000 exige aprovação válida (arquivo, hash, TTL 24 h) | `RefundPreToolHook.java`, `RefundPolicyService` |
| 9 | Gate do servidor | MCP `process_refund` | valida dono, moeda, ≤ total, idempotência, status; **> `ACME_AUTO_MAX_CENTS` sempre falha** | `RefundService.java:115-118` |
| 10 | Aprovação | humano, CLI `--refund-gate-approve` | grava `~/.acme-lab-java/approvals/<order>.json` (approved, args_hash, expires_at, consumed_at=null) | `RefundApprovalStore.java:58` |
| 11 | Retomada | **inexistente** | nada re-enfileira o e-mail nem roda o lead de novo | — |
| 12 | Resposta final | **inexistente** | cliente não recebe "reembolso aprovado/feito" | — |

## 2. Onde o fluxo quebra (ordem de gravidade)

### Bloqueantes — o fluxo HITL não fecha
1. **[C] Refund aprovado acima de R$ 100 nunca executa.** O hook do cliente libera com aprovação válida,
   mas o servidor recusa qualquer valor > `ACME_AUTO_MAX_CENTS` com `hitl_required`; `process_refund`
   não tem parâmetro de aprovação e o servidor não lê `approvals/`. Os dois gates discordam.
   `RefundService.java:115-118`.
2. **[C] No modo default (router), refund nunca é executado nem encaminhado.** O router não pode chamar
   `process_refund`, não há fila/registro de "pendente de refund" e o caso termina `RESOLVED`.
   O cliente lê "em análise", mas nenhum humano é avisado. `router-system.md:20-22`, `InboxRouterTriageService.java:129`.
3. **[C] Depois da aprovação nada acontece.** Não há retomada do caso nem resposta de acompanhamento;
   o fluxo depende de alguém lembrar de rodar o lead de novo (e aí cai no item 1).

### Inconsistências de estado / momento errado
4. **[C] Caso marcado RESOLVED cedo demais.** Router: basta `send_email` ok. Lead no consumer:
   `hitl_pending` com resposta redigida também conta como resolvido (`InboxLeadTriageService.java:61-63`).
   Um caso que espera aprovação deveria ficar pendente (ex.: `AWAITING_APPROVAL`).
5. **[C] Aprovação não é de uso único.** `consumed_at` só é gravado como `null`; nenhum código marca a
   aprovação como usada após o refund. `RefundApprovalStore.java:58`, `RefundPolicyService.java:99`.
6. **[C] Aprovação exige adivinhar os args.** O hash liga `order|amount|reason|currency`, mas a negativa do
   gate só diz "Peça aprovação humana (--refund-gate-approve)", sem o valor e o `reason_id` exatos. Se o
   humano (ou o lead na 2ª rodada) usar outro `reason_id` ("defect" × "product_defect"), o hash não bate.
   `RefundGateService.java:52-54`.
7. **[C] Gates calculam exposição diferente.** Cliente olha só o valor pedido; servidor soma reembolsos
   anteriores. Vários parciais ≤ R$ 100 passam no cliente. `RefundPolicyService` (refundedBefore = 0).

### Regras de negócio
8. **[C] Pedido COD não pago é reembolsável.** `cod_pending` + `authorize` vira "captured" no
   `verify_payment` e está em `REFUNDABLE_RAW`. Reembolsar dinheiro que não foi recebido contradiz a
   descrição da tool ("só após pagamento capturado"). `RefundService.java:33-34`, `PaymentVerificationService.java:71-75`.
9. **[C] E-mail "em análise" mostra o total como Valor.** Lê como promessa de reembolso integral.
   `RefundSupportTemplateEnrichment.java:36-39`.
10. **[C] `verify_payment` antes do refund é só instrução de prompt.** O servidor não exige; a ordem
    depende do modelo (`lead.md` passo 2-3).

### Auditoria
11. **[C] Audit do hook grava motivo e moeda errados.** `ProcessRefundToolInput` lê `reason_code`, a tool
    manda `reason_id`; o audit registra sempre `customer_request` e `BRL`. A decisão usa os campos certos.
    `ProcessRefundToolInput.java`, `RefundPreToolHook.java` (parseRequest).

### Menores / a confirmar
12. **[H]** Aprovação indexada pelo `order_id` cru: "#10003" ou UUID (aceitos pelo servidor) não acham o arquivo.
13. **[H]** Chave de idempotência escolhida pelo modelo: rodar o lead 2× pode gerar chaves diferentes;
    o teto "≤ total" do servidor impede reembolso duplo integral, não parciais.
14. **[H]** Intent por palavra-chave: "pagamento na entrega" + "reembolso" → `refund` (ok), mas "defeito"
    sem "reembolso" → `product_issue`, que não leva a refund.

## 3. O que está coerente
- Router **não** consegue reembolsar (permissão negada em código, não só no prompt).
- Servidor trava a linha do pedido (`resolveForUpdate`), valida dono, moeda, teto ≤ total e idempotência.
- Hook do cliente falha fechado: args inválidos → negado.
- Aprovação é feita fora do agente (`block_dangerous.mjs` bloqueia `--refund-gate-approve` no Claude Code).
- Ordem no lead: refund antes da resposta, e resposta cita o próximo passo.

## 4. Fluxo coerente proposto (sem implementar)
1. Router identifica refund → **registra pendência** (`refund_requests`: email_id, order_id, amount_cents
   calculado do pedido, reason_id fixo) e responde "em análise" **sem** campo Valor; status `AWAITING_REFUND`.
2. Lead/worker de refund lê a pendência → gate: ≤ R$ 100 executa; > R$ 100 grava pedido de aprovação com os
   args exatos e mostra o comando pronto.
3. Humano aprova (args do pedido de aprovação, não digitados) → evento re-enfileira o caso.
4. `process_refund` recebe a aprovação (id/hash) e o **servidor** valida e marca `consumed_at`.
5. Resposta final ao cliente (reembolso feito ou negado) e status `RESOLVED`.
6. COD não pago: negar refund ou tratar como cancelamento (decisão de negócio).

## 5. Confirmação dinâmica (pendente, pedido #10003)
| Passo | Espera-se (pelo código) |
|-------|------------------------|
| E-mail "[E2E-REFUND-B] Reembolso do pedido 10003" | intent `refund`; router: lookup_order/verify_payment → send_email `support-refund`; sem process_refund; status RESOLVED (bug 4); Valor R$ 124,90 (bug 9) |
| Lead 1ª rodada | gate cliente nega `hitl_required` sem chegar ao MCP; nada no banco |
| Aprovação humana | arquivo em approvals/ com consumed_at null |
| Lead 2ª rodada | gate cliente libera; **MCP recusa `hitl_required`** (bug 1); consumed_at continua null (bug 5) |

## 6. Checklist priorizado (2026-12-28, sem commit, para revisão)

Legenda: ✅ corrigido (com teste) · ⏳ pendente · ❓ depende de decisão sua. Números `#` = achados da seção 2.

### P1 — O fluxo de negócio não fecha sem isto
| # | Item | Estado | Onde |
|---|------|--------|------|
| 1 | Servidor MCP recusa refund > R$ 100 mesmo com aprovação humana válida: o HITL nunca termina | ❓ sem parâmetro novo na tool (decisão do Pedro); opções A/B/C na seção 7, recomendação A: servidor lê a aprovação no banco pelo `args_hash` e consome na mesma transação | `RefundService.java:115-118` |
| 4 | Caso marcado RESOLVED antes de o refund acontecer | ✅ `TriageResolutionPolicy`: refund respondido → `AWAITING_APPROVAL`; `auto_refund` só fecha com `refund_id`; "resolved: yes" do modelo não fecha caso | `inbox-core/.../TriageResolutionPolicy`, `InboxRouterTriageService`, `InboxLeadTriageService` |
| 4b | Status novo no banco | ✅ código + `infra/db/init/011_emails_awaiting_approval.sql`; ❓ aplicar no Postgres do lab antes de subir o consumer novo | `EmailAttendanceStatus`, `EmailAttendanceStateMachine` |
| 2 | Router não tinha fluxo de refund | ✅ prompt com `lookup_order → verify_payment → send_email support-refund`, sem prometer valor | `prompts/router-system.md` |
| 2b | Ninguém é avisado de refund pendente | ❓ registro `refund_requests` (ou consulta por status `AWAITING_APPROVAL`) para o humano ver a fila | — |
| 3 | Nada retoma o caso após aprovação | ❓ aprovação → re-enfileirar o e-mail (a máquina de estados já permite novo consumo de `AWAITING_APPROVAL`) | — |
| 6 | Negativa do gate sem os args exatos (humano tinha de adivinhar `reason_id`) | ✅ mensagem traz `--order/--amount/--reason/--currency` | `RefundGateService.approvalHint` |
| 5 | Aprovação reutilizável (não era de uso único) | ✅ `afterCall` grava `consumed_at` + `refund_id` após `status=succeeded` | `RefundPreToolHook`, `RefundApprovalStore.markConsumed` |
| 12 | `#10003` × `10003` viravam pedidos diferentes para o gate | ✅ `RefundOrderId.normalize` | `RefundOrderId`, `RefundRequest` |
| novo | `reason_id` com espaço: hash da aprovação ≠ hash da tool | ✅ trim no construtor de `RefundRequest` | `RefundRequest` |
| 8 | COD não pago é reembolsável (dinheiro não recebido) | ❓ regra: negar ou tratar como cancelamento | `RefundService`, `PaymentVerificationService` |

| HITL-1 | Gate (determinístico) persiste a necessidade de aprovação no banco **antes** de publicar na fila (decisão do Pedro); hoje é arquivo, criado só quando o humano aprova | ⏳ desenho na seção 7 (port no `agent-core`, adapter JPA no runtime) | `infra/db/init/012_*`, `inbox-core` |
| HITL-2 | Publicação na fila independente do gate (outbox), sem duplicação; consumer lê a fila e manda o e-mail ao aprovador (<e-mail do cliente/aprovador de teste>, via config) com resumo do histórico e motivo | ⏳ desenho na seção 7 | novo `approval-notifier` |
| HITL-3 | Resposta do aprovador ao e-mail → busca no caso completo → resumo detalhado na mesma conversa | ⏳ desenho na seção 7 | inbox (roteamento por thread) |
| HITL-4 | Botão de aprovar no e-mail | ⏳ desenho na seção 7; ❓ onde hospedar a URL e como autenticar | endpoint de aprovação |
| HITL-5 | E-mail de aprovação desacoplado do MCP (decisão do Pedro) | ✅ transporte e configuração de envio no módulo `email-delivery` (`acme.email-delivery.*`, defaults em `acme-email-delivery-defaults.yml`, token `CLOUDFLARE_API_TOKEN`); MCP e consumer usam a mesma configuração e o mesmo gateway singleton. Templates de atendimento e `send_email` do agente seguem no MCP. ⏳ notificador de aprovação + destinatário (`ACME_APPROVER_EMAILS`) | `email-delivery/`, `InboxConsumerApplication`, `SendEmailService` |
| E2E | MCP fora do Eclipse não envia e-mail (`CLOUDFLARE_API_TOKEN ausente`) | ⏳ ver seção 8 | `mcp-ecommerce-server` |

### P2 — Segurança e correção (fluxo funciona, mas com risco)
| # | Item | Estado | Onde |
|---|------|--------|------|
| novo | `amount_cents` decimal truncado (124.9 → 124 → auto) | ✅ só inteiro; senão `invalid_args` | `RefundGateService.centsVal` |
| novo | Path traversal no arquivo de aprovação (`../`) | ✅ recusado | `RefundOrderId`, `RefundApprovalStore` |
| 9 | E-mail "em análise" mostrava o total do pedido como Valor | ✅ "A definir após análise" | `RefundSupportTemplateEnrichment`, `RefundCopy` |
| 7 | Gate do cliente ignora reembolsos anteriores (vários parciais ≤ R$ 100 passam) | ❓ precisa do total reembolsado vindo do servidor | `RefundPolicyService` (`refundedBefore=0`) |
| rev | Corrida: duas chamadas simultâneas usam a mesma aprovação | ⏳ resolve junto com o #1 (reserva/consumo no servidor) | `RefundPolicyService`, `RefundPreToolHook` |
| rev | Falha ao gravar `consumed_at` só é logada | ⏳ idem #1 | `RefundPreToolHook.afterCall` |
| 10 | `verify_payment` antes do refund só por prompt | ⏳ `process_refund` verificar pagamento no servidor | `RefundService` |
| 13 | Idempotency key escolhida pelo modelo | ⏳ derivar do hash dos args | lead / `RefundService` |
| — | Router: status dependia do texto do modelo quando havia rastro de tools | ✅ com rastro, só o `ok` real do `send_email` conta | `InboxRouterTriageService.inferSendEmailOk` |

### P3 — Melhorias
| # | Item | Estado | Onde |
|---|------|--------|------|
| 11 | Audit gravava motivo/moeda errados | ✅ gate e audit usam o mesmo `parseRequest` | `RefundPreToolHook` |
| rev | Negativa por args inválidos não era registrada | ✅ log `policy_gate_denied` | `RefundPreToolHook` |
| novo | Arquivo de aprovação gravado direto | ✅ temp + move atômico | `RefundApprovalStore` |
| rev | `writeApproval` sobrescreve aprovação já consumida | ⏳ recusar ou versionar (caminho só humano, risco baixo) | `RefundApprovalStore` |
| 14 | Intent por palavra-chave ("defeito" sem "reembolso" não vira refund) | ⏳ revisar heurística | `TriageBriefBuilder:126-144` |
| — | Limite R$ 100 configurado em dois lugares (`policy/hitl-refund.json` e `ACME_AUTO_MAX_CENTS`) | ⏳ uma fonte só (ou teste que garanta igualdade) | `hitl-refund.json`, `mcp .../application.yml:50` |
| — | Endpoint `/acme-mcp` (contorno do Norton) | ❓ manter ou voltar a `/mcp` | `.mcp.json`, `application*.yml` |

### P4 — Legibilidade e manutenibilidade
| Item | Estado | Onde |
|------|--------|------|
| Regra de status espalhada em dois services (router/lead) | ✅ uma classe de domínio `TriageResolutionPolicy` no `inbox-core`; consumer só faz wiring | `inbox-core/.../domain` |
| Dois parsers de `process_refund` com campos diferentes | ✅ um só (`RefundGateService.parseRequest`); `ProcessRefundToolInput` removido | `agent-core/.../hitl` |
| Checagem "é refund?" duplicada | ✅ `TriageResolutionPolicy.isRefund` | router |
| `RefundPreToolHook` agora tem `beforeCall` e `afterCall`: o nome "Pre" engana | ⏳ renomear para `RefundGateToolHook` | `agent-core/.../hooks/policy` |
| `TriageResolutionPolicy` recebe outcome do lead como `String` (evita dependência do `caseflow`) | ⏳ enum próprio no core ou mapper explícito no consumer | `InboxLeadTriageService.resolutionOf` |
| `InboxRouterTriageService.triage` (~140 linhas) mistura loop, parse, status, score e eventos | ⏳ extrair `RouterTriageResultAssembler` | `InboxRouterTriageService` |
| `ToolResultOutcome.inferOk` decide sucesso por substring do JSON | ⏳ parse estruturado do resultado MCP (mesmo `unwrap` do hook) | `agent-core/.../hooks/outcome` |
| Enum legado `inbox_status` (com `awaiting_hitl`) sem uso, ao lado de `email_attendance_status` | ⏳ remover em script novo (confunde quem lê o schema) | `infra/db/init/001_inbox.sql:8` |
| `TriageDocument` monta status com string (`"RESOLVED"`) | ✅ usa `resolution.toAttendanceStatus().name()` | router/lead |

### Testes rodados (cópia isolada, fora do `target/` do Eclipse)
- `agent-core, inbox-core, inbox-consumer, caseflow, app`: BUILD SUCCESS. Novos: `RefundApprovalStoreTest` 5, `RefundGateServiceTest` 4, `RefundPreToolHookTest` 6, `TriageResolutionPolicyTest` 6; `RefundPolicyServiceTest` 2 sem mudança.
- `mcp-ecommerce-server` sem `SendEmailMcpToolTest` (precisa de Postgres): BUILD SUCCESS.
- Revisão independente do gate (`refund-policy-reviewer`): política intacta (R$ 100, `process_refund` em `ask` + hook, nenhum subagent com a tool); hashes de aprovações existentes com id canônico continuam batendo; ids com ponto/espaço/> 64 chars passam a ser negados (falha fechada).

### Efeito esperado no teste do pedido 10003
- Router: status `AWAITING_APPROVAL` (não RESOLVED); Valor "A definir após análise".
- Lead 1ª rodada: negativa com o comando de aprovação e os args exatos.
- Lead 2ª rodada (após aprovação): continua recusado pelo servidor até decidir o #1.

## 7. Novo requisito: aprovação humana por e-mail (desenho, sem implementar)

### Fluxo
1. **Decisão de alçada no hook/gate (determinística, sem LLM)** — decisão do Pedro. Quando `RefundPolicyService` classifica a chamada como "exige aprovação humana", o próprio gate, **antes** de negar a tool:
   - **só persiste** a necessidade no banco (`refund_approval_requests`, status `PENDING`) e, na mesma transação, a linha em `approval_outbox`. O gate **não** publica na fila.
   - A publicação é um passo **independente** (passo 2), desacoplado do gate. Ordem: classificar → persistir → (outro processo) publicar → marcar publicado.
   - Idempotente: um pedido pendente por `(order_id, args_hash)`; a 2ª negativa com os mesmos args não duplica.
   - Arquitetura: `agent-core` define a port `RefundApprovalRequestPort.registerPending(...)`; o adapter JPA fica no módulo de runtime (consumer / app). O gate não conhece banco nem Kafka.
   - Vale nos dois caminhos do gate: o hook Java (`RefundPreToolHook`, lead no consumer/app) e o hook do Claude Code (`pre_refund_gate.mjs` → jar `--refund-gate-eval`). Hoje o `--refund-gate-eval` só avalia; passaria a registrar a pendência também (ou um comando irmão), mantendo a falha fechada: se não conseguir persistir, nega do mesmo jeito.
   - Tabela: `id`, `email_id`, `order_id`, `amount_cents`, `currency`, `reason_id`, `args_hash`, `status` (`PENDING → NOTIFIED → APPROVED | REJECTED | EXPIRED → CONSUMED`), `requested_at`, `expires_at`, `decided_by`, `decided_at`, `notify_message_id`, `token_hash`.
   - Substitui o arquivo em `approvals/` como fonte única; o CLI de aprovação humana passa a gravar na mesma tabela (fallback).
   - `process_refund` **não** ganha parâmetro de aprovação (sugestão recusada).
2. **Publicação independente (outbox → Kafka `refund.approvals`)** — decisão do Pedro. Um publicador separado do gate lê `approval_outbox` com `published_at IS NULL`, publica e marca `published_at`. Garantias contra duplicação:
   - na origem: `UNIQUE (order_id, args_hash) WHERE status IN ('PENDING','NOTIFIED')` — duas negativas iguais viram uma pendência só;
   - no publicador: `SELECT … FOR UPDATE SKIP LOCKED` (vários publicadores não pegam a mesma linha); chave da mensagem = id da aprovação; producer Kafka idempotente;
   - se cair entre publicar e marcar, a mensagem pode sair 2× (at-least-once) — por isso o consumer também é idempotente (passo 3).
3. **`approval-notifier` (consumer da fila)** dispara o e-mail para o aprovador — hoje um só, `<e-mail do cliente/aprovador de teste>`, lido de config (`acme.approvals.approver-emails`), não fixo no código:
   - idempotente: só envia se conseguir `UPDATE … SET status='NOTIFIED' WHERE id=? AND status='PENDING'`; mensagem repetida não gera 2º e-mail. `send_email` com `idempotency_key` = id da aprovação.
   - Resumo do histórico: e-mails do caso, intent, tools chamadas (`process_events` / documento de triagem), status do pedido e do pagamento (tools MCP de leitura), valor, motivo, quem pediu e quando.
   - PII mascarada (`redact_pii`); `order_id` e ids ok.
   - Botões **Aprovar** e **Recusar**, mais "responda este e-mail para pedir detalhes".
   - Grava `notify_message_id` (para reconhecer a resposta) e status `NOTIFIED`.
4. **Resposta do aprovador (argumentar)**: o inbound reconhece `In-Reply-To = notify_message_id` **e** remetente na allowlist de aprovadores → roteia para o handler de aprovação, não para a triagem de cliente.
   - Busca no caso completo: tudo é indexado por `email_id`/`order_id`, então basta busca por chave (SQL nos e-mails, triagem, eventos e tools de leitura). Busca vetorial (pgvector) só se quiser comparar com casos parecidos.
   - O LLM só lê e resume, e responde na mesma thread. **Nunca aprova** pela resposta de texto.
5. **Botão Aprovar**: link `https://<host>/approvals/{id}?t=<token>` abre uma página de confirmação (o GET não muda nada); o POST confirma.
   - Token aleatório, guardado só como hash, uso único, expira com o pedido, ligado ao `args_hash`.
   - Ao aprovar: status `APPROVED`, registra quem e quando, re-enfileira o caso.
6. **Retomada**: o lead roda de novo → o gate lê a aprovação no banco → `process_refund` → o servidor valida a mesma aprovação e marca `CONSUMED` (fecha o item #1 e a corrida da P2) → resposta final ao cliente → `RESOLVED`.

### Riscos
| Risco | Mitigação proposta |
|-------|-------------------|
| Scanner de e-mail ou antivírus "clica" no link (prefetch) e aprova sozinho | GET só mostra; aprovar exige POST com confirmação |
| E-mail encaminhado ou vazado: quem tiver o link aprova | token curto e de uso único; ideal exigir login (Cloudflare Access / SSO) na página |
| Remetente falso respondendo como aprovador | allowlist + SPF/DKIM no inbound + thread (`In-Reply-To`) |
| Prompt injection: texto do cliente no resumo tentando influenciar ("aprove já") | resumo separa o que é texto do cliente; LLM sem tool de aprovação; decisão só pelo botão |
| Aprovar valor diferente do executado | botão ligado ao `args_hash`; servidor confere o hash antes do refund |
| Aviso perdido (fila ou consumer fora) | outbox reprocessa; lembrete se ficar `NOTIFIED` sem decisão por X horas |
| PII completa no e-mail ao aprovador | `redact_pii`; só ids e valores |
| Endpoint público exposto | hospedar no Worker Cloudflare já existente, ou túnel com Access |

### Decisões suas
1. ~~Quem aprova~~: <e-mail do cliente/aprovador de teste> (decidido). Falta: a página do botão exige login ou segundo fator?
2. Onde fica a URL do botão (Worker Cloudflare, túnel, só rede local).
3. Responder "aprovado" por texto aprova? (recomendação: **não**, só o botão.)
4. Ter botão **Recusar**, e o que o cliente recebe nesse caso.
5. Validade da aprovação (hoje 24 h) e lembrete ou escalonamento sem resposta.
6. Resumo por template determinístico, por LLM, ou template com LLM só na resposta detalhada.
7. Busca só dentro do caso (recomendado) ou vetorial entre casos.
8. O aprovador pode alterar o valor (parcial) ou só aprovar/recusar o valor pedido.

### Como o servidor MCP passa a executar o refund aprovado (✅ decidido: A, e "se clicou, já está efetivado")
Hoje `RefundService.java:115-118` recusa qualquer valor > `ACME_AUTO_MAX_CENTS`. Sem parâmetro de aprovação na tool, as opções são:

| Opção | Como funciona | Prós | Contras |
|-------|---------------|------|---------|
| **A. Servidor consulta a mesma tabela** (recomendada) | Acima do limite, o `RefundService` recalcula o `args_hash` dos args recebidos e procura `refund_approval_requests` `APPROVED`, não expirada, não consumida, com esse hash. Na **mesma transação** do refund: `SELECT … FOR UPDATE`, executa, marca `CONSUMED` + `refund_id` | servidor é a fonte da verdade (nenhum cliente MCP contorna); fecha a corrida e a falha de consumo da P2; tool sem mudança de contrato | MCP passa a ler o banco da inbox (já tem conexão `acme.mcp.inbox`); o hash precisa ser a mesma implementação nos dois lados (mover `RefundArgsHasher` para módulo comum) |
| **B. Executor determinístico após o botão** | Quem executa o refund aprovado é um worker (não o LLM): ao `APPROVED`, ele chama um serviço de refund interno/privilegiado com os args gravados | nenhuma rodada de LLM para executar dinheiro; args exatamente os aprovados | caminho de execução novo; ainda precisa da checagem do A no servidor para não virar porta aberta |
| C. Confiar no gate do cliente (remover/elevar o teto do servidor) | — | simples | **não recomendado**: qualquer cliente MCP sem o hook reembolsa sem aprovação |

Recomendação: **A** como regra do servidor, e opcionalmente **B** para a retomada (em vez de re-rodar o lead). Com A, o `afterCall` que hoje marca `consumed_at` no arquivo vira só log, porque o consumo passa a ser do servidor.

### Pré-requisito
Sem uma das opções acima, o botão aprova mas o refund continua recusado pelo servidor.

**Decisão do Pedro (2026-12-28): opção A, e "se clicou, já está efetivado".** O clique no botão tem de executar o reembolso, sem esperar outra rodada do agente. A opção A sozinha só faz o servidor *conferir* a aprovação; quem dispara a execução depois do clique precisa ser um passo sem LLM. Por isso o desenho final usa **A + o executor da B**:

1. **Clique** → endpoint de aprovação valida o token de uso único (ligado a `request_id` + `args_hash`, com expiração) e grava `APPROVED` em `refund_approval_requests`. Na mesma transação grava uma linha em `refund_execution_outbox`.
2. **Executor determinístico** (worker Java, sem LLM, no mesmo módulo do notificador ou no MCP): lê a outbox e chama o `RefundService` do servidor com os **args gravados na aprovação** (nunca args novos).
3. **Servidor (regra A)**: dentro da transação do refund, `SELECT … FOR UPDATE` na aprovação, recalcula o `args_hash`, confere `APPROVED`/não expirada/não consumida, executa, marca `CONSUMED` + `refund_id`. Cliente MCP nenhum contorna essa checagem.
4. **Retorno ao humano e ao cliente**: a página do clique mostra "Reembolso efetivado (refund_id …)" ou o motivo da falha; o caso vai para `RESOLVED` e o cliente recebe o e-mail support-refund já com o valor reembolsado ("Próximos passos" muda sozinho para o texto de reembolso registrado).

Da B entra só o executor; o "retomar o lead depois do clique" deixa de ser necessário. Falta decidir (Pedro): se a página do clique exige login ou segundo fator (item 1 acima) e onde ela fica (item 2).

### Reprocessamento (21:45–21:46, MCP e consumer com o módulo `email-delivery`)
- MCP e consumer reiniciados com os jars da branch `claude/lab13-e2e-refund-hitl`; e-mail `69e8d80e-…` republicado uma vez em `emails.queue`.
- Router: `lookup_order` ok → (sem `send_email` na 1ª volta; recuperação automática) → `send_email support-refund` **ok** (`provider=cloudflare`, `status=sent`). Status gravado: **`AWAITING_APPROVAL`** (regra nova funcionando).
- E-mail recebido no fio original (Re:), PT-BR, sem PII no rodapé: "Status: Sem reembolso registrado — em análise pelo suporte", **"Valor: A definir após análise"** (correção ativa), resumo do pedido.

**Adequação da resposta — o que ainda falta (novos itens):**
| # | Achado | Prioridade |
|---|--------|-----------|
| R1 | Router de novo **não chamou `verify_payment`** (só prompt; confirma item #10 → mover para código) | P2 |
| R2 | **Incoerência não tratada:** cliente diz que recebeu com defeito, mas o pedido está "Novo / Aguardando despacho" e pagamento "Pendente" (COD não pago). A resposta não questiona nem sinaliza ao humano; deveria ir para revisão ou pedir esclarecimento | P1 (regra de negócio, junto com #8) |
| R3 | "Motivo" genérico ("Consulta de suporte sobre reembolso"); o motivo do cliente (tampa com defeito, vazando) não foi registrado — o aprovador precisa dele | P2 |
| R4 | Próximo passo vago ("em análise"): sem prazo nem o que o cliente deve fazer (fotos, devolução) | P3 |
| R5 | Router precisou de "nudge" para chamar `send_email` (`router_missing_send_email_after_lookup`) — custo extra e risco de não responder | P3 |

## 9. Validação do e-mail no módulo `email-delivery` (refluxo do 10003, 21:52)

**O que o teste exercita de verdade**
| Parte | Exercitado? | Evidência |
|-------|-------------|-----------|
| MCP `send_email` → `EmailDeliveryGateway` → Cloudflare (config `acme.email-delivery`, token `CLOUDFLARE_API_TOKEN`) | ✅ | 21:46 `provider=cloudflare status=sent`; e-mail recebido no Gmail, no fio original |
| Idempotência do envio (`email_send_idempotency`) | ✅ | 21:52 mesma `idempotency_key` → replay; linha no banco não mudou (updated_at 21:46); nenhum e-mail novo |
| Status do caso após refund respondido | ✅ | `AWAITING_APPROVAL` nas duas rodadas |
| Fallback para arquivo `.eml` | só teste unitário | `EmailDeliveryGatewayTest` |
| Consumer com `EmailDeliveryGateway` (bean sobe com a mesma config) | parcial | contexto do consumer inicia; **nenhum código do consumer envia ainda** |
| Notificador de aprovação humana (outbox → fila → e-mail ao aprovador, botão, resposta com resumo) | ❌ não existe | desenho na seção 7; aguarda decisão A / A+B |

**Novos achados**
| # | Achado | Prioridade |
|---|--------|-----------|
| V1 | **Template escolhido pelo modelo varia**: na 2ª rodada o router pediu `support-delivery` para um caso de refund. Só não saiu errado porque a chave de idempotência era a mesma. Regra determinística: intent refund ⇒ `support-refund` (validar no consumer ou no MCP) | P1 |
| V2 | **Replay ignora o conteúdo**: mesma chave com template diferente devolve "sent" do envio anterior sem avisar. Deveria detectar conflito (chave igual, template/assunto diferente) e falhar ou registrar | P2 |
| V3 | **Log do MCP diz `ok=true template=support-delivery`** num replay — enganoso; incluir `replay=` (entra na revisão de qualidade) | P3 |
| V4 | Router continua sem `verify_payment` e precisando de nudge para `send_email` (R1/R5) | P2 |


## 10. Decisões das pendências (2026-12-29, por voz)

1. **Login na página de aprovação:** sim, login; **sem segundo fator** (é um lab).
2. **Onde fica a página do botão:** num serviço que o lab já tem (sem subir serviço novo).
3. **Prazo no e-mail:** não citar prazo de análise (o projeto não define um).
4. **start-lab.ps1:** passa a incluir `-Djdk.net.unixdomain.tmpdir` apontando para `%USERPROFILE%\.acme-lab-java\run\sockets`, contornando o erro de conexão HTTP local na pasta `AppData\Local\Temp`.
5. **Correção do router** (forçar `support-refund` em reembolso): commitada e colocada no ar no consumer.
