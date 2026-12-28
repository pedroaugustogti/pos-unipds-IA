# Correlação: configurações Claude Code / Agent SDK ↔ Spring AI / Spring Boot

**Escopo:** leitura do repositório. Não lidos por política: `.env`, `local/application-secrets.yml`.
**Versões no pom raiz:** Spring Boot 4.2.1, Spring AI 2.1.1, anthropic-java 3.18.0, JDK 25.
**Atualização (2026-12-28):** repositório git na raiz `pos-unipds-IA/` (o lab fica na subpasta `modulo-13-certificacao-architect-professional/13-lab-agent-workflow-ecommerce-java`). Branch de trabalho: `chore/upgrade-boot-4.2.1-spring-ai-2.1.1`. O `mcp-ecommerce-server` foi reorganizado por fluxo (ver §5). Referências antigas a `domain/`, `persistence/evershop` e `XEmailTemplate` foram trocadas pelas classes atuais. Build com JDK 25 (`mvn install -DskipTests`) passa; `mvn test` falha só em `SendEmailMcpToolTest`, que precisa de Postgres (pré-existente).

Todos os caminhos são relativos à raiz do repositório.

---

## 1. Tabela de correspondência

### 1.1 Instruções, rules e memória

| Configuração Claude | Equivalente / contato no Spring AI | Observação |
|---|---|---|
| `CLAUDE.md` (raiz) | Não há arquivo equivalente. Regras de orquestração e governança ficam em código e em `caseflow/src/main/resources/prompts/lead.md` e `lead-orchestrated.md` | `CLAUDE.md` é lido pelo Claude Code; o runtime Java só recebe o prompt de `caseflow/.../prompts/` (`AgentPromptLoader`, `CasePromptBuilder`) |
| `.claude/rules/engineering-standards.md` (paths: agent-core, caseflow, app, mcp, inbox-*, model-reliability, hooks, skills) | Padrões aplicados por convenção: `@ConfigurationProperties` em `agent-core/.../config/LabProperties.java`, `mcp-ecommerce-server/.../config/AcmeMcpProperties.java`, `inbox-core/.../config/InboxProperties.java`, `inbox-obs/.../ObsProperties.java` | Regra "zero hardcode" é violada em `mcp-ecommerce-server/src/main/resources/acme-mcp-defaults.yml` (ver §3) |
| `.claude/rules/refund-safety.md` (paths: policy, hitl, hooks, skill hitl-refund-gate) | `agent-core/src/main/resources/policy/hitl-refund.json` + `agent-core/src/main/java/com/acme/lab/hitl/RefundPolicyService.java` + `RefundGateService.java` + `RefundArgsHasher.java` + `RefundApprovalStore.java` | Regra "falha fechada" aparece no hook `pre_refund_gate.mjs` e no gate Java |
| `.claude/rules/ecommerce-pii.md` (paths: mcp, inbox-*, data) | Tool `redact_pii` em `mcp-ecommerce-server/.../tools/EcommerceMcpTools.java`; `mcp-ecommerce-server/.../support/PiiUtils.java`; `agent-core/.../observability/LogRedactor.java`; `agent-core/.../observability/CaseAuditLogger.java` | Hook `post_audit.mjs` grava só nomes de campos, não valores |
| Memória de projeto (`/channel_private/MEMORY.md`, fora do repo) | Não existe no repo. Equivalente mais próximo: `docs/ADR/*.md` e `docs/DEBUGGING.md` | Decisões de projeto estão em ADRs; estado operacional não |

### 1.2 Permissões (`.claude/settings.json` → `permissions`)

| Configuração Claude | Equivalente no Spring AI | Observação |
|---|---|---|
| `allow`: `mcp__ecommerce__lookup_customer`, `lookup_order`, `verify_payment`, `extract_email`, `redact_pii`, `report_delivery_delay`, `report_product_issue` | `agent-core/src/main/resources/config/tool-permissions.yaml` (papéis `lead`, `router`, `subagent_lookup`, `subagent_payment`) → `agent-core/.../policy/ToolPermissionPolicy.java`, filtro em `policy/ToolCallbackFactory.java` | Dois conjuntos de permissão independentes (Claude e Java). Nenhum teste cruza os dois |
| `ask`: `mcp__ecommerce__process_refund` | `tool-permissions.yaml` (`lead.allow: process_refund`) + gate em `ToolCallbackFactory.java` → `hooks/policy/RefundPreToolHook.java` → `RefundGateService` | No Spring o refund é permitido ao papel `lead` e passa pelo gate; no Claude é "ask" + hook |
| `allow`: `mcp__ecommerce__send_email` (ajustado em 2026-12-28: saiu de `ask`) | `tool-permissions.yaml` (`lead.allow: send_email`, `router.allow: send_email`) + `hooks/policy/SendEmailPolicyHook.java` (só templates `support-*`, exige `email_id`, nega `purchase-*`) | Fluxo sem trava de confirmação nos dois lados. Continua valendo o filtro de template do hook Java |
| `ask`: `Bash(git push *)`, `Bash(git commit *)`, `Edit(.claude/settings.json)` | Não há equivalente Java (são controles do Claude Code) | — |
| `deny`: `Read(./.env*)`, `Read(./local/application-secrets.yml)`, `Edit` dos mesmos | Não há equivalente Java. `.gitignore` cobre `.env`, `local/application-secrets.yml`, `**/application-secrets.yml`, `**/application-local.yml` | Segredos entram por `spring.config.import` de `acme-lab-secrets-import.yml` (opcional) |
| `deny`: `Edit`/`Write(data/approvals/**)` | Escrita de aprovação só pelo CLI `app/.../cli/RefundGateCommand.java` (`--refund-gate-approve`) → `RefundApprovalStore.writeApproval` | Duplicado no hook `block_dangerous.mjs` (ver §3) |
| `deny`: `Bash(*--refund-gate-approve*)` | Mesma função do CLI `--refund-gate-approve` (`app/.../RefundGateCommand.java`) | Defesa em profundidade: settings + regex no hook |
| `deny`: `git push --force`, `rm -rf`, `curl | bash`, `sudo` | Não há equivalente Java. Equivalente de bloqueio por regex: `block_dangerous.mjs` | Regex com limite de palavra; mesma lista no hook |
| `defaultMode: acceptEdits`, `disableBypassPermissionsMode` | Não há equivalente Java | Controle apenas do Claude Code |
| `model: haiku` | `app/src/main/resources/application.yml` → `acme.lab.lead-model` (`ACME_LEAD_MODEL`, default `claude-haiku-4-5-20251001`) e `spring.ai.anthropic.chat.options.model` | Aliases diferentes (`haiku` × ID explícito) |
| `env.ACME_LAB` = `ecommerce-support-java` | Nenhum arquivo `.java`/`.yml` do repo lê `ACME_LAB` (busca feita) | Variável sem efeito conhecido |

### 1.3 Hooks (`.claude/settings.json` → `hooks`)

| Hook Claude | Arquivo | Equivalente no Spring AI | Observação |
|---|---|---|---|
| PreToolUse `Bash` | `.claude/hooks/block_dangerous.mjs` | Não há equivalente Java | Só bloqueia comandos de shell |
| PreToolUse `mcp__ecommerce__process_refund` | `.claude/hooks/pre_refund_gate.mjs` | `agent-core/.../hooks/policy/RefundPreToolHook.java` + `app/.../cli/RefundGateCommand.java` (`--refund-gate-eval`) | O hook Node chama o jar Java: uma única fonte de regra. Falha fechada (exit 2) |
| PreToolUse `mcp__ecommerce__.*` | `.claude/hooks/log_event.mjs` | `agent-core/.../hooks/observe/McpAuditToolHook.java` → `observability/CaseAuditLogger.java` | Java grava em `<dataDir>/audit/sdk-hooks.jsonl` (`CaseAuditLogger`); Claude grava em `data/audit/hooks.jsonl` |
| PostToolUse `mcp__ecommerce__.*` | `.claude/hooks/post_audit.mjs` → `data/audit/post-tool.jsonl` | `hooks/observe/ToolInvocationTraceHook.java`, `caseflow/.../report/CaseToolInvocationRow.java` | Audit só de nomes de campos (sem PII) |
| PostToolUseFailure | `log_event.mjs` | `hooks/outcome/ToolResultOutcome.java` | — |
| SubagentStart / SubagentStop | `log_event.mjs` | `agent-core/.../agent/SubagentRunner.java`, `SubagentDefinition.java` | Lógica de subagente existe nos dois lados |
| Biblioteca comum | `.claude/hooks/lib/hook-io.mjs` (`CLAUDE_PROJECT_DIR`, leitura do payload) | `hooks/chain/ToolHookChain.java`, `hooks/spi/ToolHook.java` | SPI Java: `ToolHook.beforeCall` / `afterCall` |

### 1.4 Subagentes, skills e comandos

| Configuração Claude | Equivalente no Spring AI | Observação |
|---|---|---|
| `.claude/agents/email-triage.md` (tools: Read, Grep, Glob, `extract_email`; sem `process_refund`) | Papel Java `subagent_lookup`/`router` + `caseflow/src/main/resources/prompts/` | Sem papel Java específico para triage; `extract_email` está negado para `lead` em `tool-permissions.yaml` |
| `.claude/agents/customer-lookup.md` (tools: `lookup_customer`; maxTurns 3) | `tool-permissions.yaml` → `subagent_lookup` (`lookup_*`) | `maxTurns` do Claude não tem equivalente; Java usa `acme.lab.max-tool-turns` (24) e `router-max-turns` (8) |
| `.claude/agents/payment-check.md` (`lookup_order`, `verify_payment`) | `tool-permissions.yaml` → `subagent_payment` | Papéis batem |
| `.claude/agents/refund-policy-reviewer.md` (somente leitura; revisa `policy/` e `hitl`) | Não há equivalente em runtime. Testes: `agent-core/src/test/java/com/acme/lab/hitl/RefundPolicyServiceTest.java` | Revisão é processo humano/Claude, não código |
| `disallowedTools: mcp__ecommerce__process_refund` (em todos os agentes) | `tool-permissions.yaml` (`deny: process_refund` em `router`, `subagent_*`) | Mesma regra, duas fontes |
| Skills `hitl-refund-gate`, `refund-with-hitl`, `payment-verify`, `order-customer-lookup`, `email-intake` (ajustada em 2026-12-28: sem `extract_email`), `compose-reply` (ajustada em 2026-12-28: outcomes do `lead.md` e envio por `send_email`), `inbox-sync`, `inbox-consume`, `inbox-db`, `inbox-e2e`, `subagent-brief` (`.claude/skills/*/SKILL.md`) | Não há mecanismo de skill em Java. Skills orquestram chamadas a `mvn` e ao CLI `app` (regra de `engineering-standards.md`) | Ver §3: skills referenciam scripts Python inexistentes |
| `/resolve-case <eml>` (`.claude/commands/resolve-case.md`) | `app/.../cli/CaseRunCommand.java` (`--case=<path> --orchestrated`), `caseflow/.../CaseRunner.java`, `CaseOrchestrator.java`, `MonolithicCaseFlow.java` | Comando Claude descreve o fluxo; CLI Java executa |
| `/approve-refund ORD-2002` (`approve-refund.md`) | `app/.../cli/RefundGateCommand.java` (`--refund-gate-approve --order --amount --reason --approver --ttl-hours`) | Comando só imprime a linha de aprovação; não grava (regra de HITL) |
| `/inbox-sync` (`inbox-sync.md`) | `inbox-producer/.../InboxSyncCli.java` (`--sync`) | — |
| `/inbox-consume` (`inbox-consume.md`) | `inbox-consumer/.../InboxConsumerApplication.java`, `kafka/InboxQueueListener.java` | — |

### 1.5 MCP (`.mcp.json` e `spring.ai.mcp`)

| Configuração Claude | Equivalente no Spring AI | Observação |
|---|---|---|
| `.mcp.json` → `mcpServers.ecommerce` (`type: http`, `http://localhost:8090/mcp`) | `app/src/main/resources/application-mcp-remote.yml` e `inbox-consumer/src/main/resources/application-mcp-remote.yml` → `spring.ai.mcp.client.streamable-http.connections.ecommerce` (`ACME_MCP_HTTP_URL`, `ACME_MCP_HTTP_ENDPOINT`) | Nome `ecommerce` é o mesmo nos dois lados; prefixo `mcp__ecommerce__` existe só no Claude |
| Nome do servidor (no handshake MCP) | `mcp-ecommerce-server/src/main/resources/application-http.yml` (`spring.ai.mcp.server.name: acme-ecommerce`, `version: 2.4.0`) | Nome do servidor (`acme-ecommerce`) diferente do nome da configuração (`ecommerce`). Não é erro, mas confunde |
| Porta 8090 | `mcp-ecommerce-server/.../application-http.yml` → `server.port` = `ACME_MCP_HTTP_PORT` (default 8090) | Consistente |
| Nomes das tools (`mcp__ecommerce__<nome>`) | `EcommerceMcpTools.java` com `@McpTool(name = "...")` (ex.: `lookup_customer`, `process_refund`, `redact_pii`) + enum `agent-core/.../toolloop/enums/EcommerceMcpToolName.java` | Enum e `@McpTool` precisam bater; não há teste que confira |
| Lista de tools permitidas (`permissions.allow`) | `tool-permissions.yaml` + `ToolPermissionPolicy.isAllowed` | Ver §1.2 |
| Transporte do servidor | `mcp-ecommerce-server/src/main/resources/application.yml` (`stdio: true`) × `application-http.yml` (`stdio: false`, `protocol: STREAMABLE`) | Perfil `default` do servidor é `http`; `stdio: true` no base é sobrescrito |
| Cliente MCP (SYNC, `toolcallback.enabled`, `request-timeout`) | `app/.../application-mcp-remote.yml`, `application-eclipse-debug.yml` (`ACME_MCP_CLIENT_REQUEST_TIMEOUT` 300s) | — |
| Conexão MCP no inbox-consumer | `inbox-consumer/src/main/java/com/acme/lab/inbox/consumer/config/McpClientStartupLogger.java` | — |

### 1.6 Chat model, advisors e opções

| Configuração Claude | Equivalente no Spring AI | Observação |
|---|---|---|
| Modelo (`model: haiku`) | `spring.ai.anthropic.api-key` = `${ANTHROPIC_API_KEY}`; `spring.ai.anthropic.chat.options.model` = `acme.lab.lead-model`; `max-tokens: 8192` (`app/src/main/resources/application.yml`) | `ANTHROPIC_API_KEY` vem do ambiente (não lido) |
| Modelos por papel | `agent-core/src/main/resources/config/models.json`, `model-reliability/src/main/resources/config/model-reliability.json`, `agent-core/.../observability/llm/ModelCatalog.java`, `CostEstimator.java` | Três catálogos de modelos (ver §3) |
| Subagentes com `model: haiku` | `ToolLoopLlmOptions.model`, `ToolLoopChatOptionsFactory.java` (`AnthropicChatOptions.builder().model(...)`) | — |
| Opções de tool (`tool_choice`, paralelismo) | `agent-core/.../toolloop/prompt/ToolLoopChatOptionsFactory.java` → `AnthropicChatOptions.toolChoice(...)`, `.disableParallelToolUse(true)`; `ToolLoopToolUsePolicy` | Equivalente a "uma tool por vez" |
| Bean `ChatClient` | `agent-core/src/main/java/com/acme/lab/config/ChatClientConfig.java` (`ChatClient.builder(chatModel).build()`) | Sem advisors configurados |
| Advisors | Nenhum tipo `Advisor` no código de produção (busca feita) | Equivalente funcional: `ToolHookChain` e `ToolLoopHistoryProcessor.java` (compactação de histórico) |
| Loop de tools | `agent-core/.../agent/ToolLoopEngine.java`, `toolloop/ToolLoopCoordinator.java`, `toolloop/tool/ToolLoopToolRoundExecutor.java` | Equivalente ao loop do Agent SDK |
| Limites de turnos | `acme.lab.max-tool-turns` = 24; `acme.lab.router-max-turns` = 8 (`acme-agent-defaults.yml`) | Ver `maxTurns` em §1.4 |
| Cache de prompt | `docs/ADR/006-cache-control-spike.md` (proposto, spike) | Nenhum `CacheControl` no código; flag `acme.lab.cache-control-enabled` citada na ADR não existe em `LabProperties` (ver §3) |
| Prompt do lead | `caseflow/src/main/resources/prompts/lead.md`, `lead-orchestrated.md`, `inbox-consumer/.../prompts/router-system.md`, `inbound-id-extract-system.md` | — |
| Limiares de refund | `hitl-refund.json` (`auto_max_cents` 10000, `require_human_approval_all` false, `approval_ttl_hours` 24, `approval_single_use` true) e `mcp-ecommerce-server/.../application.yml` (`acme.mcp.auto-max-cents` = `ACME_AUTO_MAX_CENTS`, default 10000) | Duas fontes para o mesmo limiar (ver §3) |

### 1.7 Política HITL de refund (equivalência de ponta a ponta)

| Etapa | Claude Code | Spring AI |
|---|---|---|
| Política | `CLAUDE.md` (regra) e `.claude/rules/refund-safety.md` | `policy/hitl-refund.json` → `RefundPolicy.java` → `RefundPolicyService.evaluate` (`exposure = refunded_before + amount`, `> auto_max_cents` exige aprovação) |
| Gate pré-execução | `pre_refund_gate.mjs` (chama `java -jar app/target/*-exec.jar --refund-gate-eval`) | `RefundPreToolHook` (in-process, via `ToolCallbackFactory`) e `RefundGateCommand --refund-gate-eval` |
| Aprovação | `/approve-refund` imprime o comando; humano roda no terminal | `RefundGateCommand --refund-gate-approve` → `RefundApprovalStore.writeApproval` (`data/approvals/{order_id}.json`) |
| Vínculo da aprovação | — | `RefundArgsHasher.java` (`sha256([order_id, amount_cents, reason_id, currency])`), uso único, TTL 24 h |
| Barreira final | Servidor MCP | `mcp-ecommerce-server/.../refund/service/RefundService.java` (linha ~115: `refundedBefore + amountCents > autoMaxCents` → `hitl_required`) |
| Falha fechada | exit 2 se jar ausente, timeout 60 s ou exit ≠ 0 | `RefundGateService` nega por padrão |
| Limitação documentada | O hook não lê o banco: `refunded_before_cents = 0` (limite inferior); o servidor recalcula | — |

---

## 2. Pontos de contato resumidos

1. **Dois runtimes, uma regra de refund.** O Claude Code chama o jar Java (`--refund-gate-eval`), e o runtime Spring usa `RefundPreToolHook` diretamente. Ambos leem `hitl-refund.json`. O servidor MCP é a barreira final.
2. **Tool names são o elo.** `mcp__ecommerce__<tool>` (Claude) = `@McpTool(name)` (Spring) = `EcommerceMcpToolName` (enum). Qualquer renomeação exige mudar os três.
3. **Papéis de subagente.** `.claude/agents/*.md` (tools + `disallowedTools`) ↔ `tool-permissions.yaml` (`subagent_lookup`, `subagent_payment`, `router`, `lead`).
4. **Comandos são wrappers de CLI.** `/resolve-case`, `/approve-refund`, `/inbox-sync`, `/inbox-consume` chamam `app` ou módulos `inbox-*`.
5. **Segredos e `.env` estão bloqueados nos dois lados.** `settings.json` `deny` e `.gitignore`. A leitura por código depende de `spring.config.import` opcional.

---

## 3. Lacunas e duplicações

### 3.1 Lacunas (algo descrito que não existe ou não confere)

| # | Lacuna | Onde | Impacto |
|---|---|---|---|
| L1 | ~~`lead.md` mandava rodar scripts Python inexistentes.~~ **Resolvido em 2026-12-28:** `lead.md` reescrito sem Python; o gate fica no `process_refund` (servidor e hook) | `caseflow/src/main/resources/prompts/lead.md` | Ainda existe a skill `hitl-refund-gate` que usa `--refund-gate-eval` do jar (CLI Java), sem script Python |
| L2 | `app/src/main/resources/harness/acerto-cases.json` cita `policy/hitl-refund.yaml`; o arquivo real é `hitl-refund.json` | `_regra` em `acerto-cases.json` | Documentação desatualizada |
| L3 | ADR-006 propõe `acme.lab.cache-control-enabled` e `CacheControlPolicy`; nenhum dos dois existe | `docs/ADR/006-cache-control-spike.md` × `LabProperties.java` | ADR "proposta" sem código; ok se o status continuar "spike" |
| L4 | `.gitignore` ignora só `**/eclipse-workspace/data/audit/`, mas os hooks gravam em `data/audit/hooks.jsonl` e `data/audit/post-tool.jsonl`, e o Java grava em `<dataDir>/audit/sdk-runner.jsonl` e `sdk-hooks.jsonl` (`CaseAuditLogger.java`) | `.gitignore` × `.claude/hooks/*.mjs` × `CaseAuditLogger.java` | Risco de versionar trilha de auditoria. `data/cases/` e `data/approvals/` estão ignorados |
| L5 | `ToolPermissionPolicy` (Java) e os `.md` de agentes (Claude) não são comparados por nenhum teste | `tool-permissions.yaml` × `.claude/agents/*.md` | Divergência silenciosa de permissões |
| L6 | `@McpTool(name)` × `EcommerceMcpToolName` × `tool-permissions.yaml` sem teste de consistência | `EcommerceMcpTools.java` × enum × yaml | Renomear uma tool quebra só em runtime |
| L7 | ~~`send_email` era "ask" no Claude e liberado no `lead` do Java.~~ **Resolvido em 2026-12-28:** `send_email` agora é `allow` no Claude; no Java continua liberado com filtro de template e `email_id` | `settings.json` × `tool-permissions.yaml` × `SendEmailPolicyHook.java` | Envio sem confirmação humana, por decisão do Pedro. Reavaliar se o fluxo mudar |
| L12 | ~~`lead.md` e `email-intake/SKILL.md` mandavam usar `mcp__ecommerce__extract_email`, que lança `ToolFailure("ainda não portado")`.~~ **Resolvido em 2026-12-28:** ambos passaram a ler o `.eml` direto | `EcommerceMcpTools.java` (~linha 163) × `lead.md` × `email-intake/SKILL.md` | Intake depende do modelo ler o `.eml`. Portar `extract_email` no Java é o caminho para ter parser oficial |
| L8 | `acme.lab.max-tool-turns` e `maxTurns` dos agentes Claude não são o mesmo limite | `application.yml` × `.claude/agents/*.md` | Limites diferentes por runtime |
| L9 | `ACME_LAB` em `settings.json.env` não é lido por nenhum código Java | `.claude/settings.json` | Variável sem efeito conhecido |
| L10 | Não há `data/` no checkout (esperado: runtime). Hooks gravam com `best-effort`, então falha de audit é silenciosa | `log_event.mjs`, `post_audit.mjs` | Ausência de trilha passa despercebida |
| L11 | `refund-policy-reviewer` (agente) tem `Read, Grep` mas o gate depende de `RefundPolicyServiceTest`; não há job de CI que rode a revisão | `.claude/agents/refund-policy-reviewer.md` | Revisão só manual |

### 3.2 Duplicações (mesma regra em mais de um lugar)

| # | Duplicação | Locais | Risco |
|---|---|---|---|
| D1 | **Limiar de R$100** | `hitl-refund.json` (`auto_max_cents`) × `mcp-ecommerce-server/application.yml` (`acme.mcp.auto-max-cents`, env `ACME_AUTO_MAX_CENTS`) × `CLAUDE.md` × `.claude/rules/refund-safety.md` × `RefundPolicyServiceTest` | **Alto.** O JSON e o servidor usam fontes diferentes. Se mudar um, o outro continua 10000 |
| D2 | **Bloqueio de `--refund-gate-approve`** | `settings.json` `deny` × `block_dangerous.mjs` (regex) | Baixo (defesa em profundidade), mas precisa manter as duas |
| D3 | **Bloqueio de escrita em `data/approvals/`** | `settings.json` `deny` (Edit/Write) × `block_dangerous.mjs` (regex `>` e `cp`) | Baixo |
| D4 | **Negação de `process_refund` para subagentes** | `.claude/agents/*.md` (`disallowedTools`) × `tool-permissions.yaml` (`deny`) | Médio, ver L5 |
| D5 | **Lista de tools permitidas** | `settings.json` `permissions.allow` × `tool-permissions.yaml` × `EcommerceMcpToolName` | Médio, ver L6 |
| D6 | **Conexão MCP** | `.mcp.json` × `app/.../application-mcp-remote.yml` × `inbox-consumer/.../application-mcp-remote.yml` × `application-http.yml` (porta 8090) | Baixo; três lugares para trocar a URL |
| D7 | **Modelo padrão** | `settings.json` `model: haiku` × `application.yml` (`claude-haiku-4-5-20251001`) × `agent-core/.../config/models.json` × `model-reliability/.../model-reliability.json` × `ModelCatalog.java` | Médio: quatro catálogos de modelo; o modelo mais novo (Haiku 5.5) não aparece como default |
| D8 | **Fluxo do caso** | `resolve-case.md` (comando) × `lead.md` (prompt) × `CLAUDE.md` (orquestração) × `SKILL.md` (`refund-with-hitl`, `hitl-refund-gate`) | Quatro descrições do mesmo fluxo |
| D9 | **Email e domínio remetente** | `mcp-ecommerce-server/.../acme-mcp-defaults.yml` (`from`) × `application.yml` (`email-from`) | Baixo |

### 3.3 Violações da regra "zero hardcode" (`engineering-standards.md`)

| Onde | O que está fixo | Recomendação |
|---|---|---|
| `mcp-ecommerce-server/src/main/resources/acme-mcp-defaults.yml` (`cloudflare.account-id`) | Identificador de conta Cloudflare | Mover para env (`CLOUDFLARE_ACCOUNT_ID`) ou `local/`. Não é segredo, mas é dado de conta |
| Mesmo arquivo (`api-base-url`, `from`, `from-name`) | URL e remetente | Aceitável como default, mas listar como override por env |
| `RefundPolicyService.java` (`POLICY_LOCATION = "classpath:/policy/hitl-refund.json"`) | Caminho da política em constante, não em `@ConfigurationProperties` | Migrar para propriedade tipada (`acme.lab.policy-location`) |

---

## 4. Itens não verificados

- `AgentPromptLoader`, `SubagentDefinition` e `SubagentRunner` foram listados, mas não lidos em detalhe.
- `RefundApprovalStore` e `RefundGateCommand` foram lidos só nas linhas de flags.
- Testes: só `mvn test` na raiz foi executado (ver cabeçalho). A única falha é `SendEmailMcpToolTest` (precisa de Postgres).
- Não foram lidos `.env` nem `local/application-secrets.yml`.

## 5. Estrutura atual do `mcp-ecommerce-server` (2026-12-28)

O módulo deixou de usar os pacotes `domain/`, `persistence/evershop/` e as classes `XEmailTemplate` por template. Cada fluxo agora tem seu pacote, com DTO, serviço e e-mail próprios.

| Pacote (`com/acme/ecommerce/mcp/…`) | Conteúdo |
|---|---|
| `purchase/` | Pedido e cliente (`entity/`, `repository/`), `service/PurchaseOrderService`, `service/OrderMcpMapper`, `dto/OrderRef`, `dto/OrderToolViews`, e-mail `PurchaseConfirmationEmail*` |
| `payments/` | Transação de pagamento (`entity/PaymentTransactionEntity`, `repository/`), `service/PaymentVerificationService`, e-mails `PaymentIdentifiedEmail*` e `SupportPaymentEmail*` |
| `refund/` | `service/RefundService` (limiar HITL), e-mails `PaymentRefundedEmail*` e `SupportRefundEmail*` |
| `delivery/` | `service/DeliveryReportService`, e-mails `ShipmentDeliveredEmail*` e `SupportDeliveryEmail*` |
| `shipped/` | E-mail `ShipmentShippedEmail*` |
| `cancel/` | E-mail `ShipmentCanceledEmail*` |
| `email/typed/shared/` | Registro tipado de templates: `EmailTemplateType` (enum com id, caminho HTML e flag de suporte), `TypedEmailTemplateRegistry`, `TypedEmailTemplate`, `EmailTemplateStrategy`, `EmailTemplateParams`, `EmailTemplateLoader`, `EmailTemplateUtil`, `EmailTransportConnection`, `TypedEmailContent` |
| `email/common/`, `email/support/` | Envio (`application/SendEmailService`, `delivery/cloudflare`), correlação de resposta de suporte e enriquecimento de templates de suporte |
| `tools/EcommerceMcpTools` | Tools `@McpTool` (fonte dos nomes `mcp__ecommerce__*`) |
| `support/ToolFailure` | Falha padronizada das tools |

**Efeito na correspondência:** as seções §1.5 (tools) e §1.7 (limiar HITL) continuam válidas. O elo de nomes passa a ser `@McpTool(name)` em `tools/EcommerceMcpTools` × `EcommerceMcpToolName` × `tool-permissions.yaml`. Para e-mail, o tipo do template é `EmailTemplateType`, não mais uma classe por template.
