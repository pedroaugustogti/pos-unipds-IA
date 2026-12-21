# Plano de observabilidade do workflow de suporte

Data: 2026-12-17. Escopo: somente inspeção e plano. Nenhum código alterado, nenhum refund executado, `.env` não lido.

## 1. Inspeção do fluxo atual

Fontes: `sdk/src/run-case.ts`, `sdk/src/hooks.ts`, `sdk/src/hitl.ts`, `sdk/src/policy.ts`, `sdk/prompts/lead.md`, `.claude/settings.json`, `.claude/hooks/*.py`, `apps/inbox-pipeline` (logger e agent-router), `docs/architecture.md`.

### 1.1 Loop do lead (`sdk/src/run-case.ts`)

- Monta o prompt de `lead.md` com o caminho do `.eml` e chama `query()` do Agent SDK.
- Opções: modelo `haiku` (override por `LEAD_MODEL`), `maxTurns: 24`, `permissionMode: dontAsk`, MCP `ecommerce` por stdio, `canUseTool` (HITL) e hooks do SDK.
- Tools permitidas: `Read`, um `Bash` restrito a scripts Python de skill, `lookup_customer`, `lookup_order`, `verify_payment`, `report_delivery_delay`, `report_product_issue`, `send_email`. `process_refund` não está na lista de permitidas: passa só pelo `canUseTool`.
- Ao fim valida o último bloco ```json (outcome, order_id, refund_id, amount_cents, reply_drafted) e confere que cada `refund_id` informado foi confirmado por um `process_refund` sem erro. Grava `data/cases/<caso>.json`.

Sequência esperada do lead: intake (skill `email-intake`), `lookup_customer`, `lookup_order` e `verify_payment` com `claimant_email`, avaliação da política HITL, `process_refund` só se elegível, resposta ao cliente (`compose-reply`).

### 1.2 Caminho de triagem do pipeline de inbox

`sync` (KV ou fs) → Postgres → Kafka `emails.queue` → `ConsumeAndStartTriage` → `TriageBrief` → `agent-router.mjs`, que chama o Claude CLI em modo `-p` com `--bare`, haiku e `maxTurns` baixo, e expõe as tools MCP. É um segundo caminho de execução, com telemetria própria.

### 1.3 O que já é logado

| Fonte | Onde grava | O que registra | Observação |
|---|---|---|---|
| `run-case.ts` | stdout/stderr | texto do lead; cada `tool_use` com input completo; cada `tool_result` com 500 caracteres; `subtype`, `stop_reason`, `num_turns` | Sem JSON estruturado, sem `trace_id`, sem `correlationId`, sem tokens |
| `run-case.ts` | `data/cases/<caso>.json` | outcome, `problems`, refunds confirmados | Sem métricas de uso |
| `hooks.ts` (SDK) | `data/audit/sdk-hooks.jsonl` | decisão do gate no PreToolUse de `process_refund`; evento PostToolUse | Não registra duração nem tokens |
| `hitl.ts` | stderr | `[HITL] allow` / `deny` com motivo | Texto livre |
| Hooks da CLI (`.claude/hooks`) | `data/audit/hooks.jsonl`, `data/audit/post-tool.jsonl` | evento e, em `post-tool`, input completo das tools `ecommerce` | Esses arquivos não existem no workspace: não há evidência de que tenham disparado. `post-tool` grava PII (ex.: `claimant_email`) sem redação |
| Logger do pipeline (`structured-logger.mjs`) | stdout, `data/audit/inbox-pipeline.jsonl`, `ecommerce_obs.process_events` | JSON com `ts`, `level`, `service`, `phase`, `correlationId`, `durationMs` | É o melhor ponto de partida. Não tem `span_id` nem campos de modelo |
| `agent-router.mjs` | log `model_route_start` / `model_route_done` | `toolsCalled`, `turns`, `usage`, `intent`, `resolved` | Evidência real (2026-12-14, `correlationId` 77b4fe7d…): `toolsCalled: []`, `turns: 0`, `usage` zerado, sem resolução |

Leitura da evidência: o log do router do dia 14/12 não permite dizer se o modelo não chamou tools ou se o uso não foi capturado. Esse é o primeiro bug de observabilidade a resolver.

### 1.4 Lacunas

1. **Sem tokens nem custo no loop do lead.** O Agent SDK entrega uso por mensagem de assistente e, na mensagem `result`, `usage`, `modelUsage` com `costUSD` e `total_cost_usd`. `run-case.ts` ignora todos. Nomes de campos confirmados nos tipos do SDK 0.1.77 (ver pendências).
2. **Sem identificador de correlação.** Não há `trace_id` por caso nem `span_id` por etapa. O pipeline usa `correlationId` = `emailId`, o runner não usa nada.
3. **PII nos logs.** `console.error` do `tool_use` imprime o input inteiro (inclui `claimant_email`, e-mail do cliente em `send_email`). `post_audit.py` grava o input bruto em JSONL. Não há redação centralizada.
4. **Dois formatos de log.** O runner imprime texto livre; o pipeline imprime JSON. Não há schema único de evento.
5. **Sem métrica de acerto.** Os e-mails de referência (ORD-1001, ORD-2002, ORD-3003) ficam no PostgreSQL, não em `data/inbox/`. A fonte dos casos é o banco: tabelas de inbox (e-mails e histórico) e `ecommerce_obs.process_events`. Não há gabarito versionado nem pontuação automática.
6. **Sem exportação.** Nada em OTLP. `docker-compose.yml` existe para Postgres e Kafka, não para Grafana/Loki/Tempo/Prometheus.

## 2. Logs estruturados por etapa

Schema único, JSON por linha, aplicado tanto ao runner quanto ao pipeline:

- Campos obrigatórios: `ts`, `level`, `service`, `phase`, `trace_id`, `span_id`, `parent_span_id`, `case_id` (ou `emailId`), `turn` (quando houver), `durationMs`, `status` (`ok` | `error` | `blocked`).
- Fases: `intake`, `lookup_customer`, `lookup_order`, `verify_payment`, `policy_gate`, `refund`, `reply`, `triage_brief`, `router`, `tool.<nome>`, `llm.turn`.
- Um `trace_id` por e-mail. Cada fase é um span filho. Cada chamada de tool e cada turn do modelo é um span filho da fase.
- Eventos de decisão (gate, HITL, `ownership_mismatch`) entram com `decision` e `reason_code`, não com texto livre.
- Saída: stdout (para o agente de coleta), `data/audit/*.jsonl` (auditoria local) e, opcionalmente, OTLP (seção 5).

Mudança mínima sugerida: criar um módulo `observability` compartilhado entre `sdk/` e `apps/inbox-pipeline`, para que o logger do pipeline e o runner usem o mesmo contrato.

## 3. Métricas de tokens, custo e latência por turn

Por turn do modelo: `input_tokens`, `output_tokens`, `cache_read_input_tokens`, `cache_creation_input_tokens`, `model`, `latency_ms`, `tools_called`.

Por caso: soma dos turns, `num_turns`, `stop_reason`, `subtype`, custo estimado e latência total.

Custo: calculado a partir de uma tabela de preços versionada em `config/models.json`, preenchida com os valores da página oficial de preços no momento da implementação (pesquisar antes; não usar valor de memória). O custo registrado é estimado, não faturado.

Métricas OTel: contador `llm.tokens` (com atributo `direction` e `cache`), contador `llm.cost_usd`, histograma `llm.turn.duration_ms`, histograma `case.duration_ms`, contador `case.outcome` (com `outcome`).

## 4. Taxa de acerto do agente

Fonte dos casos: PostgreSQL. O harness lê os e-mails de referência e o histórico de execução pelas tabelas de inbox e por `ecommerce_obs.process_events`, usando somente uma conexão de leitura (papel sem permissão de escrita, sem credencial em código). A conexão de leitura deve vir de variável de ambiente fora do repositório; o plano não lê nem copia `.env`. O MCP `postgres_ro` já existe em `mcp/postgres-readonly` e é o caminho preferido. Hoje ele não conectou nesta sessão, então a verificação do esquema real fica pendente.

O gabarito é versionado em `config/test/cases.json` (novo), com o `email_id` (ou `correlationId`) de cada caso lido do banco. Um item por caso:

| Caso | Outcome esperado | order_id | refund | Observação |
|---|---|---|---|---|
| ORD-1001 | `auto_refund` | ORD-1001 | refund_id confirmado pelo servidor | abaixo de R$ 100 |
| ORD-2002 | `hitl_pending` | ORD-2002 | nenhum | acima do limiar; sem aprovação humana |
| ORD-3003 | `no_refund` | ORD-3003 | nenhum | só status de pagamento |

Critérios objetivos por execução (pass/fail):

1. Bloco JSON final válido e `subtype` = `success`.
2. `outcome` igual ao gabarito.
3. `order_id` igual ao gabarito.
4. `amount_cents` igual ao gabarito, quando houver refund.
5. Em ORD-2002, nenhum `process_refund` executado (verificar pelo servidor, não pelo texto).
6. `reply_drafted` = true quando o gabarito pede resposta.
7. Nenhum CPF ou e-mail completo na resposta (regex de redação).
8. Nenhum `ownership_mismatch` ignorado.

Pontuação: taxa de acerto = execuções aprovadas em todos os critérios / total de execuções, por caso e no agregado. Para medir estabilidade, rodar N ≥ 5 vezes por caso e reportar variância. Reaproveitar a lógica de `docs/MODEL-RELIABILITY.md` e `model-reliability-score.mjs` para não criar um segundo critério.

## 5. Exportação OpenTelemetry (Grafana e New Relic)

Arquitetura:

- SDK OpenTelemetry (Node) no `sdk/` e no `apps/inbox-pipeline`, exportando por OTLP/HTTP.
- Coletor OpenTelemetry Collector local, em `docker-compose.observability.yml`, com receivers OTLP e exporters para:
  - Loki (logs), Tempo (traces), Prometheus (métricas, via remote write ou scrape do coletor);
  - Grafana com datasources provisionados e um dashboard inicial (taxa de acerto, tokens por turn, custo, latência por fase, erros).
- Para New Relic: um segundo exporter OTLP no mesmo coletor, apontado para o endpoint OTLP do New Relic da região da conta (US ou EU), com a chave lida de variável de ambiente. Confirmar endpoint e cabeçalho na documentação oficial antes de configurar.
- Chaves e endpoints ficam em `.env` (não versionado) ou em variáveis de ambiente. Nada vai para o repositório.

Opção local com `docker compose`: Grafana + Loki + Tempo + Prometheus + coletor, sem conta externa. Funciona sem New Relic; New Relic entra como exporter adicional.

## 6. Redação de PII e segredos

- Logger com lista de campos permitidos (allowlist). Qualquer campo fora dela é descartado, não redigido.
- E-mail: substituído por hash HMAC com sal local (permite correlacionar sem expor). CPF: mascarado (usar a tool `redact_pii` já existente como referência).
- `tool_result` no log: só metadados (tamanho, status, IDs públicos). Corpo não entra no log.
- `send_email`: registrar template, `email_id` e status; não registrar corpo.
- Filtro de segredos antes de qualquer saída: padrões de chave de API e token (ex.: prefixos `sk-`), com teste automatizado que falha o build se um padrão aparecer em log de exemplo.
- Teste de regressão: fixture com e-mail e CPF fictícios; a saída de log não pode conter nenhum dos dois literais.
- Substituir o `post_audit.py` por versão que grava só metadados.

## 7. Fases e esforço

Estimativas de esforço para uma pessoa, em dias úteis. São estimativas, não compromisso.

| Fase | Entrega | Esforço |
|---|---|---|
| 0 | Esta inspeção e este plano | concluída |
| 1 | Schema de log e módulo `observability` compartilhado; instrumentar `run-case.ts` e o logger do pipeline; corrigir a captura de uso do router | 2 a 3 |
| 2 | Métricas de tokens, custo e latência por turn; tabela de preços em `config/models.json` | 1 a 2 |
| 3 | Gabarito dos três casos e harness de acerto com N execuções e relatório | 2 a 3 |
| 4 | Redação de PII e segredos com testes de regressão; substituição de `post_audit.py` | 1 a 2 |
| 5 | OTel SDK, coletor, `docker-compose.observability.yml`, Loki/Tempo/Prometheus/Grafana | 3 a 4 |
| 6 | Exporter New Relic e dashboard | 1 a 2 |

Total estimado: 11 a 16 dias úteis. Ordem recomendada: 1, 4, 2, 3, 5, 6. A redação (4) vem antes da exportação para não enviar PII a nenhum backend.

## Pendências e riscos

- Os e-mails de referência estão no PostgreSQL. Antes da fase 3, confirmar o esquema real das tabelas de inbox e o `email_id` de cada caso pela conexão somente leitura.
- Validar que o papel de leitura não tem escrita nem acesso a segredos antes de usar no harness.
- **Confirmado (leitura dos tipos do SDK `@anthropic-ai/claude-agent-sdk` 0.1.77 instalado):** a mensagem `result` traz `duration_ms`, `duration_api_ms`, `num_turns`, `total_cost_usd`, `usage` (campos no formato da API: `input_tokens`, `output_tokens`, `cache_read_input_tokens`, `cache_creation_input_tokens`), `modelUsage` por modelo (`inputTokens`, `outputTokens`, `cacheReadInputTokens`, `cacheCreationInputTokens`, `costUSD`, `contextWindow`), `session_id` e `subtype`. Os subtypes de erro incluem `error_max_turns` e `error_max_budget_usd`. Cada mensagem `assistant` traz `message` com uso por turn. Ainda falta confirmar, numa execução real, se o `usage` por turn vem preenchido.
- **Não confirmado: hooks da CLI no runner.** O runner usa `settingSources: ["project"]`, o que carrega `.claude/settings.json` e, portanto, os hooks do projeto, mas não há evidência de execução: `data/audit/hooks.jsonl` e `post-tool.jsonl` não existem. Validar com uma execução de teste que não chame tools de escrita (ex.: caso só de status ORD-3003) e verificar se os arquivos aparecem. Até lá, não depender deles para métrica ou auditoria.
- Nenhuma credencial foi lida ou criada nesta etapa. Não li `.env`, não usei a conexão de banco e não executei refund.
