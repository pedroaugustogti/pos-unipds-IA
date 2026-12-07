# Resumo geral — CCAR-P (Exam Guide v1.1, vigência 7 dez 2026)

> Qual guia vale? O da **data da sua prova**: até 6 dez → v1.0 (julho 2026, 63 itens); a partir de 7 dez → **v1.1** (este material). Um guia "1.1" de novembro mudou só registro/suporte — não confundir.

## 1. O que mudou (v1.0 → v1.1)

### Formato

| Item | v1.0 (até 6 dez) | **v1.1 (7 dez)** |
|------|------------------|------------------|
| Itens | 63 | **70** (**60 pontuados** + 10 não pontuados, não identificados) |
| Tempo | 120 min | 120 min → ~**1 min 43 s/item** (era ~1 min 54 s) |
| Formato | MC + MR | MC **baseada em cenário**; cada item diz quantas respostas marcar |
| Corte | 720 (100–1000) | 720 |
| Taxa / validade | US$ 175 / 12 meses | igual |
| Objetivos | 38 tasks | **39 skills nomeadas** (cada uma com parágrafo "o que é medido") |
| Foundations | — | **Recomendado**, não obrigatório; escopo **assumido como conhecimento prévio** |

### Pesos

| Domínio | v1.0 | **v1.1** | Δ | Itens aprox. (de 60) |
|---------|------|----------|---|----------------------|
| D3 Integration | 19% | **21%** | +2 | ~13 |
| D1 Solution Design & Architecture | 17% | **18%** | +1 | ~11 |
| D4 Evaluation, Testing & Optimization | 16% | **17%** | +1 | ~10 |
| D5 Governance, Safety & Risk | 14% | **16%** | +2 | ~10 |
| D2 Models, Prompting & Context | 13% | **13%** | 0 | ~8 |
| D7 Developer Productivity & Ops | 7% | **8%** | +1 | ~5 |
| D6 Stakeholder Comm. & Lifecycle | 14% | **7%** | **−7** | ~4 |

Leituras: **D6 caiu pela metade**; D3 e D5 ganham mais; D3 é o maior domínio nas duas edições. D5+D3+D4 somam **54%**.

### Conteúdo novo/enfatizado (fontes: velza, certdrill, YAID, szymonpaluch)

- Seleção de **superfície de implantação** (Anthropic API × Bedrock × Vertex AI × Microsoft Foundry) e **runtime de agente** (Messages loop × Agent SDK/Claude Code headless self-hosted × Managed Agents) — D1.6.
- **Migração de versão de modelo** (depreciação + regressão) — D4.7.
- **Compliance como controle arquitetural** (residência, ZDR, PII, audit log, tenant isolation) — D5.5; o texto da v1.1 **não nomeia mais** GDPR/HIPAA/FedRAMP.
- Permission modes (`default`, `acceptEdits`, `plan`, `auto`, `dontAsk`, `bypassPermissions`) e managed settings — D7.
- Redação "skill-based": cada objetivo diz o que **identificar** e o que **especificar**.

## 2. Estratégia de tempo e técnica

| Técnica | Como aplicar |
|---------|--------------|
| **Ritmo** | 70 itens/120 min ⇒ checkpoints: item 18 aos 30 min · 35 aos 60 · 53 aos 90 · 70 aos 120 (revisão ~8 min sobrando) |
| **Itens não pontuados** | Não dá para identificar; trate todos como valendo |
| **Quantas respostas?** | Leia **primeiro** a última linha ("selecione N"). Marque exatamente N |
| **Leitura em 3 passes** | (1) pergunta/verbo (identificar? especificar? escolher?) → (2) restrições duras no cenário → (3) alternativas |
| **Restrição dura primeiro** | Residência, compliance, irreversibilidade eliminam opções antes de comparar preferências |
| **Eliminação** | Descarte: "só prompt" para enforcement; "mais capacidade" quando a causa é outra; "recusar o projeto"; "aumentar temperature=0 para garantir" |
| **Causa, não sintoma** | Logs mostram sintoma; escolha a correção na camada que o causa (wrapper, retrieval, tool, modelo) |
| **Menor mudança que resolve** | A resposta correta costuma ser a mais **direta e proporcional** (idempotency key, gate só no irreversível) |
| **Marcar e voltar** | Item > 2,5 min → marque, escolha melhor palpite, siga |
| **Armadilha do "mais complexo"** | Arquitetura mais sofisticada raramente é a resposta; vence a que atende a restrição com menor custo/ownership |
| **Palavras-gatilho** | "sempre/nunca/100%" → inviável (D6) · "retry + side effect" → idempotency · "pausar tudo" → HITL só no irreversível · "dados no perímetro" → superfície |

## 3. Cola rápida por domínio

### D1 (18%)
- Restrição dura (residência atestada) → marketplace da nuvem da firma; **trade-off**: lag de features + ownership do runtime/estado de sessão.
- **ZDR ≠ residência**. Espelhar dados ≠ residência.
- Workflow para caminhos previsíveis; agentic quando o caminho é incerto; delegar a humano o irreversível/alto stakes.
- Orquestrador/subagente: falha em fronteira de tarefa, síntese ou observabilidade.

### D2 (13%)
- Tier: menor modelo que passa no eval com SLA. Prompt: corrigir underspecification sem over-constrain.
- Cache: conteúdo **estável antes** do dinâmico; breakpoints. Memory/compaction/context editing para agentes longos.

### D3 (21%)
- Least privilege por tool/subagente; remover/restringir/trocar por padrão eficiente.
- Credenciais fora do contexto; escopo por usuário (authz) — nada de token amplo.
- Retry após side effect → **idempotency key**. Rate limit → backoff com jitter, fila, Batch, fallback routing.
- Retrieval: RAG pré-construído × busca agentic × corpus completo; contextual retrieval.
- MCP × API/CLI × agent-to-agent: pelo estado, latência, segurança.
- Instrumentação: falha silenciosa ⇒ métrica/alerta de **qualidade**, não só infra.

### D4 (17%)
- Pós-falha: qual **dimensão** faltava (acurácia, groundedness, latência, custo, safety, security)?
- Evals derivados do processo de negócio; juiz com viés (posição, verbosidade, self-preference, drift) → calibrar com humano.
- Design experimental: nº de trials por caso, controle de variância.
- Migração de modelo: pin → retune → re-baseline → rollback.

### D5 (16%)
- Guardrail no **caminho de misuse**, não genérico. Injeção via doc/tool/MCP/skill de terceiro ⇒ isolar privilégio.
- HITL só no **irreversível/high-stakes**. Confidence threshold ≠ gate determinístico.
- Risco ranqueado por exposição (superfície de ataque, esgotamento de quota, supply-chain).
- Bias: tratar conforme a **origem** (dados × prompt × avaliação).

### D6 (7%)
- "100% / sempre" ⇒ SLO estatístico + gate. Disponibilidade composta = produto.
- ADR: restrição do stakeholder tratada, alternativas reais, **trade-offs + risco residual** com dono.
- Handoff: premissa/dependência/runbook ausente que **bloqueia** a operação.

### D7 (8%)
- Central (managed) = o que protege a organização; por time (plugin/repo) = o que acelera.
- CI sem humano ⇒ `dontAsk` + allowlist + `--max-turns` + runner isolado; `bypassPermissions` só em sandbox.
- Hook/permission deny = enforcement; `CLAUDE.md`/prompt = guidance.
- Código de IA ⇒ **humano nomeado**, aprovação pré-merge, CODEOWNERS, branch protection; IA revisora = apoio.

## 4. Pegadinhas transversais

| Pegadinha | Correção |
|-----------|----------|
| Preferência de feature vence compliance | Restrição dura vence |
| "Instruir o modelo no prompt" para garantir | Controle arquitetural/determinístico |
| Gate humano em todo tool call | Gate só onde reversibilidade/stakes exigem |
| Confidence threshold como controle | Não confiável para irreversível |
| Aumentar timeout/reduzir retries | Não resolve side effect duplicado |
| Mais contexto/mais modelo | Pode violar custo/latência; escolher a alavanca de menor custo |
| Review por IA substitui humano | Ownership e aprovação humanos |
| Corrigir só o log/sintoma | Corrigir causa raiz |

## 5. Plano de revisão (Dias 19–24)

| Dia | Foco |
|-----|------|
| 19 | Cola rápida + armadilhas D3/D1 |
| 20 | D4/D5 + 3 amostras do guia (ver [`AMOSTRAS_GUIA.md`](./AMOSTRAS_GUIA.md)) |
| 21 | D2/D7: modos, hooks, cache |
| 22 | D6 + escrever 1 ADR + 1 memo de SLA |
| 23 | Simulado cronometrado ([`SIMULADO_01.md`](./SIMULADO_01.md)) |
| 24 | Revisão de erros; descanso |

## Formato (resumo)

70 itens · 60 pontuados · 120 min · corte **720** · US$ 175 · validade 12 meses · Pearson OnVUE/centro · retake 14/30/90 dias, máx. 4 em 12 meses

## Fontes

- Exam Guide v1.1: [`../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md`](../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
- szymonpaluch.com — CCAR-P exam guide (pesos antes/depois) · DEV.to (mudanças de 7 dez) · velza.com / certdrill.io / YAID / certshield (comparativos v1.0 × v1.1)
- Docs Anthropic: Developer Platform, Claude Code / Agent SDK, MCP, Managed Agents
- [`../../README.md`](../../README.md)
