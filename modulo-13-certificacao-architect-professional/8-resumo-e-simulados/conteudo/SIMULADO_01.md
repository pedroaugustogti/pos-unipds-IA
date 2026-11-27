# Simulado 01 — CCAR-P (D6 + D7, itens originais)

> Cronometrar: 1 min 43 s por item. Material original de estudo; **não** é o exame oficial. Marque o número de respostas indicado.
> Os demais domínios devem ser praticados com o [`AMOSTRAS_GUIA.md`](./AMOSTRAS_GUIA.md) e itens próprios (D3 e D1 primeiro).

## Itens

**1 (D6.1 — selecione 1).** Contrato de SaaS com agente Claude de atendimento: "99,99% de disponibilidade ponta a ponta; respostas corretas em 100% dos casos; latência p99 < 2 s". Fluxo: API de modelo → retrieval → CRM → gateway. Qual ação do arquiteto é mais adequada?
- A. Aceitar e adicionar no system prompt "nunca errar".
- B. Reformular como SLOs mensuráveis (disponibilidade composta com modo degradado, qualidade estatística em eval, latência p95 por etapa) e definir exclusões/remédio.
- C. Recusar o projeto.
- D. Mudar para `temperature=0` para garantir 100% correto.

**2 (D6.2 — selecione 1).** Um ADR escolhe "Anthropic API + Managed Agents" citando velocidade. Jurídico exigiu inputs do modelo no perímetro da nuvem da firma; o ADR não menciona essa restrição. Qual revisão é mais apropriada?
- A. Adicionar parágrafo de benefícios.
- B. Registrar a restrição, comparar alternativas viáveis (marketplace da nuvem, runtime self-hosted), explicitar trade-offs aceitos (lag de features, ownership do runtime) e risco residual com dono e gatilho.
- C. Anexar link ao design doc.
- D. Declarar que ZDR resolve a residência.

**3 (D6.3 — selecione 2).** O handoff inclui diagrama e README. Operações receberá picos 3× em eventos sazonais. Quais lacunas **bloqueiam** a operação?
- A. Ausência de runbook e alerta para 429/rate limit.
- B. Falta de logo do projeto.
- C. Dependência MCP crítica sem dono, SLA ou fallback.
- D. README sem histórico de commits.

**4 (D7.1 — selecione 1).** 40 times, cada um com `.claude/` próprio; houve uso de `bypassPermissions` em laptop com credenciais. Qual abordagem?
- A. Pedir no `CLAUDE.md` para não usar bypass.
- B. Managed settings (deny de segredos, `disableBypassPermissionsMode`, allowlist de marketplace) + plugin versionado para o workflow comum; skills de domínio por time.
- C. Colocar deny em `settings.local.json`.
- D. Proibir Claude Code.

**5 (D7.2 — selecione 1).** Job de CI de PR review fica pendente aguardando aprovação de permissão. Deve ser somente leitura. Qual configuração?
- A. `bypassPermissions` com todas as tools.
- B. `--permission-mode dontAsk` com `--allowedTools Read Grep Glob "Bash(git diff:*)"`, `--max-turns` e saída JSON em runner isolado.
- C. `default` e um humano aprova no console.
- D. `plan` com Edit habilitado.

**6 (D7.2 — selecione 2).** Quais afirmações sobre guardrails são verdadeiras?
- A. Hook `PreToolUse` com exit 2 bloqueia a chamada de forma determinística.
- B. `CLAUDE.md` garante que o modelo nunca execute `rm -rf`.
- C. Deny rules vencem allow rules.
- D. `acceptEdits` também aprova qualquer comando Bash.

**7 (D7.3 — selecione 1).** Auditoria: PRs do agente em `payments/` foram mesclados por bot após CI verde. Qual controle preserva o ownership humano?
- A. Segundo modelo revisa e aprova.
- B. Branch protection com aprovação humana obrigatória + CODEOWNERS (2 aprovações em `payments/**`, incluindo Segurança) + agente sem permissão de merge/push + atestação do autor.
- C. Aumentar cobertura de testes gerados.
- D. Review pós-merge semanal.

## Gabarito e racional

1. **B** — "100%/99,99%" sobre componente probabilístico e cadeia de dependências é inviável; reformular mantém o objetivo (A é prompt≠enforcement; C é excessivo; D reduz variância, não garante).
2. **B** — cobre restrição ignorada, alternativas, trade-offs e residual (D confunde ZDR com residência).
3. **A, C** — bloqueiam operação sob pico/falha; B e D são irrelevantes.
4. **B** — controle crítico é central/imutável; produtividade vai por plugin; `CLAUDE.md`/local não são enforcement.
5. **B** — `dontAsk` falha fechada sem prompts; bypass é excessivo para leitura.
6. **A, C** — B é guidance; D falso (só edições).
7. **B** — gate pré-merge humano e responsabilidade nomeada; A, C, D não preservam ownership.
