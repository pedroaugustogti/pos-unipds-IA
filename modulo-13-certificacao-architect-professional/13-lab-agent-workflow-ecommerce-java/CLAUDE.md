# Acme Commerce — Support Workflow Lab (Java / Spring AI)

Versão Java do lab CCAR-P. Mesmo workflow de agent do lab 11 (TypeScript): intake → consulta de cliente → verificação de pagamento → refund (auto ou HITL) → resposta. Visão geral e módulos em `README.md` e `docs/architecture.md`.

## Stack

- JDK 25 (`release 25`), Maven multi-módulo (`pom.xml` raiz), Spring Boot 4.2.1, Spring AI 2.1.1, `com.anthropic:anthropic-java` 3.18.0.
- Módulos: `agent-core` (loop, hooks, política HITL), `caseflow` (orquestração de caso), `app` (CLI Spring Boot: `--case`, `--harness`, `--refund-gate-eval`), `mcp-ecommerce-server` (MCP HTTP em `http://localhost:8090/mcp`), `email-delivery` (transporte de e-mail compartilhado por MCP e inbox-consumer), `inbox-core` / `inbox-producer` / `inbox-consumer` / `inbox-obs` (pipeline JPA + Kafka).
- Política: `agent-core/src/main/resources/policy/hitl-refund.json` (`auto_max_cents` = 10000, ou seja R$100).
- Config e segredos: `application*.yml` nos módulos; `local/application-secrets.yml` e `.env` são proibidos de ler.

## Build e teste

No Windows use o wrapper que força JDK 25:

```powershell
.\mvn-jdk25.cmd -q install -DskipTests      # reactor completo
.\mvn-jdk25.cmd test                         # testes unitários
.\mvn-jdk25.cmd -q -pl app -am package -DskipTests   # jar do app, usado pelo hook de refund
```

Conhecido: `mcp-ecommerce-server` tem `SendEmailMcpToolTest` que sobe o contexto JPA e precisa de Postgres. Sem o banco ele falha; é pré-existente e não é regressão de dependência.

## Orquestração (lead)

1. Mapear frentes antes de qualquer subagent: intake → lookup → payment → gate → reply.
2. Subagents (`.claude/agents/`) fazem só leitura. Não têm `process_refund`.
3. Refund e movimento de dinheiro ficam no lead + gate HITL. Nunca no subagent.
4. Gap sem dado: pare e pergunte, ou registre em `data/approvals/`. Não invente aprovação.

## Governança (obrigatório)

- Gate HITL: `amount_cents` ≤ 10000 = auto; acima = exige aprovação humana explícita, de uso único, por 24 h, ligada ao hash dos args (`RefundPolicyService`).
- `process_refund` está em `permissions.ask` e no hook `pre_refund_gate.mjs`, que chama o jar Java com `--refund-gate-eval`. Falha fechada.
- Aprovação é feita por humano com `--refund-gate-approve` (fora do agente). O hook `block_dangerous.mjs` bloqueia essa chamada dentro do Claude Code.
- Nunca inventar `customer_id`, `order_id`, `payment_id` ou `refund_id`. Usar só o que vier das tools ou dos arquivos do caso.
- Respostas ao cliente em PT-BR, sem PII completa; citar `order_id` e o próximo passo.

## Comandos úteis

- `/resolve-case data/inbox/01-refund-request.eml`
- `/approve-refund ORD-2002`
- `/inbox-sync` · `/inbox-consume`

## Referências

- Regras: `.claude/rules/` (engenharia, segurança de refund, PII).
- Hooks: `.claude/hooks/` (Node, portável, sem Python). Usam `$CLAUDE_PROJECT_DIR`.
- Permissões: `.claude/settings.json`.
