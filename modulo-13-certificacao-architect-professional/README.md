# Módulo 13 — Claude Certified Architect Professional (CCAR-P)

Trilha prática de preparação para a certificação **Claude Certified Architect — Professional**.

> Material de estudo independente. Não é afiliado à Anthropic; simulados são originais e não preveem a prova.  
> Outline oficial: Exam Guide v1.1 (vigência **7 dez 2026**) em [`09-certificado/`](./09-certificado/).  
> Retake (score **650**, corte 720): [`10-report-fail/`](./10-report-fail/) · prioridade em [`retake-content/`](./10-report-fail/retake-content/).  
> Foundations (CCAR-F) é **recomendado**, não obrigatório — o guia assume o escopo Foundations como conhecimento prévio.

---

## Sumário

1. [Formato da prova](#formato-da-prova)
2. [Como usar](#como-usar)
3. [Cronograma e pastas](#cronograma-e-pastas)
4. [Mapa dos objetivos (blueprint)](#mapa-dos-objetivos-blueprint)
5. [Hábitos de prova](#hábitos-de-prova)
6. [Fora de escopo / foco Professional](#fora-de-escopo--foco-professional)
7. [Fontes](#fontes)

---

## Formato da prova

| Campo | Valor |
|-------|--------|
| Código | **CCAR-P** |
| Itens | **70** (60 pontuados + 10 unscored) |
| Formato | MC baseada em cenário; cada item indica quantas respostas selecionar |
| Tempo | **120 min** |
| Corte | **720 / 1000** |
| Taxa | US$ 175 |
| Validade | 12 meses |
| Entrega | Pearson OnVUE e/ou centro |

Resumo + cola rápida: [`08-resumo-e-simulados/conteudo/RESUMO_GERAL.md`](./08-resumo-e-simulados/conteudo/RESUMO_GERAL.md) · Amostras do guia: [`AMOSTRAS_GUIA.md`](./08-resumo-e-simulados/conteudo/AMOSTRAS_GUIA.md)

Guia completo PT: [`09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md`](./09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)

---

## Como usar

1. Siga o [mapa dos objetivos](#mapa-dos-objetivos-blueprint) na ordem de peso (D3 → D1 → D4 → D5 → D2 → D7 → D6).
2. Em cada domínio: `conteudo/ESTUDO.md` → arquivo do objetivo → `exemplos/` (artefatos e código) → autoteste com as amostras em `08-resumo-e-simulados/`.
3. Cruze o Exam Guide PDF/PT em `09-certificado/` + docs oficiais Anthropic.
4. `08-resumo-e-simulados/conteudo/` — resumo, mudanças v1.1, técnicas de prova, questões amostra com racional e simulado.

---

## Cronograma e pastas

Ordem de estudo por **peso** (pastas numeradas pelo domínio oficial 1–7).

| Ordem estudo | Pasta | Domínio oficial | Peso | Dias |
|--------------|-------|-----------------|------|------|
| 1º | [03-integration](./03-integration/) | D3 Integration | **21%** | 1–4 |
| 2º | [01-solution-design-architecture](./01-solution-design-architecture/) | D1 Solution Design and Architecture | **18%** | 5–7 |
| 3º | [04-evaluation-testing-optimization](./04-evaluation-testing-optimization/) | D4 Evaluation, Testing, and Optimization | **17%** | 8–10 |
| 4º | [05-governance-safety-risk](./05-governance-safety-risk/) | D5 Governance, Safety, and Risk Management | **16%** | 11–13 |
| 5º | [02-models-prompting-context](./02-models-prompting-context/) | D2 Claude Models, Prompting, and Context Engineering | **13%** | 14–15 |
| 6º | [07-developer-productivity-ops](./07-developer-productivity-ops/) | D7 Developer Productivity and Operational Enablement | **8%** | 16–17 |
| 7º | [06-stakeholder-lifecycle](./06-stakeholder-lifecycle/) | D6 Stakeholder Communication and Lifecycle Management | **7%** | 18 |
| 8º | [08-resumo-e-simulados](./08-resumo-e-simulados/) | Integração + simulados | — | 19–24 |
| — | [09-certificado](./09-certificado/) | Exam Guide + artefatos | — | — |
| — | [10-report-fail](./10-report-fail/) | Score report fail + retake priorizado | — | pós-tentativa |
| — | [11-lab-agent-workflow-ecommerce](./11-lab-agent-workflow-ecommerce/) | Lab Claude Code + Agent SDK (e-mail → HITL refund) | — | hands-on |
| — | [12-lab-ecommerce-evershop](./12-lab-ecommerce-evershop/) | Lab EverShop local (storefront + admin) | — | hands-on |

Cada `N-*/conteudo/ESTUDO.md` indexa os objetivos do domínio.  
`N-*/exemplos/` — casos corporativos, snippets (TS/Python/YAML) e artefatos por domínio.

---

## Mapa dos objetivos (blueprint)

Alinhado ao Exam Guide CCAR-P v1.1.

### D1 — Solution Design and Architecture (18%)

| Obj | Tema | Arquivo local |
|-----|------|---------------|
| 1.1 | Task Delegation Between Claude and Humans | [`11-delegacao-claude-humanos.md`](./01-solution-design-architecture/conteudo/11-delegacao-claude-humanos.md) |
| 1.2 | End-to-End Architecture Evaluation | [`12-avaliacao-arquitetura-e2e.md`](./01-solution-design-architecture/conteudo/12-avaliacao-arquitetura-e2e.md) |
| 1.3 | Architectural Pattern Selection | [`13-selecao-padrao-arquitetural.md`](./01-solution-design-architecture/conteudo/13-selecao-padrao-arquitetural.md) |
| 1.4 | Orchestrator and Subagent Decomposition | [`14-orquestrador-subagente.md`](./01-solution-design-architecture/conteudo/14-orquestrador-subagente.md) |
| 1.5 | Value-Based Architectural Decisions | [`15-decisoes-orientadas-valor.md`](./01-solution-design-architecture/conteudo/15-decisoes-orientadas-valor.md) |
| 1.6 | Deployment Surface and Agent Runtime Selection | [`16-superficie-runtime.md`](./01-solution-design-architecture/conteudo/16-superficie-runtime.md) |

### D2 — Claude Models, Prompting, and Context Engineering (13%)

| Obj | Tema | Arquivo local |
|-----|------|---------------|
| 2.1 | Model Tier Selection | [`21-selecao-tier-modelo.md`](./02-models-prompting-context/conteudo/21-selecao-tier-modelo.md) |
| 2.2 | System Prompt Diagnosis and Revision | [`22-diagnostico-system-prompt.md`](./02-models-prompting-context/conteudo/22-diagnostico-system-prompt.md) |
| 2.3 | Prompting Technique Selection | [`23-tecnicas-prompting.md`](./02-models-prompting-context/conteudo/23-tecnicas-prompting.md) |
| 2.4 | Context Composition and Token Economics | [`24-contexto-tokens.md`](./02-models-prompting-context/conteudo/24-contexto-tokens.md) |
| 2.5 | Cache Breakpoints and Reusable Packaging | [`25-cache-breakpoints.md`](./02-models-prompting-context/conteudo/25-cache-breakpoints.md) |
| 2.6 | Reasoning Effort and Context Lifecycle | [`26-reasoning-lifecycle.md`](./02-models-prompting-context/conteudo/26-reasoning-lifecycle.md) |

### D3 — Integration (21%)

| Obj | Tema | Arquivo local |
|-----|------|---------------|
| 3.1 | Least-Privilege Tool Configuration | [`31-least-privilege-tools.md`](./03-integration/conteudo/31-least-privilege-tools.md) |
| 3.2 | Authentication and Authorization Posture | [`32-authn-authz.md`](./03-integration/conteudo/32-authn-authz.md) |
| 3.3 | Relieving the Binding Performance Constraint | [`33-restricao-desempenho.md`](./03-integration/conteudo/33-restricao-desempenho.md) |
| 3.4 | Instrumentation and Monitoring Gaps | [`34-instrumentacao-monitoramento.md`](./03-integration/conteudo/34-instrumentacao-monitoramento.md) |
| 3.5 | Retrieval Architecture Selection | [`35-arquitetura-retrieval.md`](./03-integration/conteudo/35-arquitetura-retrieval.md) |
| 3.6 | Connection Mechanism Selection | [`36-mecanismo-conexao.md`](./03-integration/conteudo/36-mecanismo-conexao.md) |
| 3.7 | Progressive Discovery vs. Monolithic Context | [`37-descoberta-progressiva.md`](./03-integration/conteudo/37-descoberta-progressiva.md) |
| 3.8 | Production Reliability Controls | [`38-confiabilidade-producao.md`](./03-integration/conteudo/38-confiabilidade-producao.md) |

### D4 — Evaluation, Testing, and Optimization (17%)

| Obj | Tema | Arquivo local |
|-----|------|---------------|
| 4.1 | Evaluation Coverage Gaps | [`41-lacunas-avaliacao.md`](./04-evaluation-testing-optimization/conteudo/41-lacunas-avaliacao.md) |
| 4.2 | Deriving Evaluations from Business Processes | [`42-evals-processos-negocio.md`](./04-evaluation-testing-optimization/conteudo/42-evals-processos-negocio.md) |
| 4.3 | LLM-as-Judge Design and Bias | [`43-llm-as-judge.md`](./04-evaluation-testing-optimization/conteudo/43-llm-as-judge.md) |
| 4.4 | Experimental Design for Configuration Comparison | [`44-design-experimental.md`](./04-evaluation-testing-optimization/conteudo/44-design-experimental.md) |
| 4.5 | Root-Cause Isolation from Logs and Traces | [`45-causa-raiz-logs.md`](./04-evaluation-testing-optimization/conteudo/45-causa-raiz-logs.md) |
| 4.6 | Cost and Latency Optimization | [`46-custo-latencia.md`](./04-evaluation-testing-optimization/conteudo/46-custo-latencia.md) |
| 4.7 | Model Version Migration | [`47-migracao-versao-modelo.md`](./04-evaluation-testing-optimization/conteudo/47-migracao-versao-modelo.md) |

### D5 — Governance, Safety, and Risk Management (16%)

| Obj | Tema | Arquivo local |
|-----|------|---------------|
| 5.1 | Guardrail Placement | [`51-posicionamento-guardrails.md`](./05-governance-safety-risk/conteudo/51-posicionamento-guardrails.md) |
| 5.2 | Prompt Injection Surface and Controls | [`52-prompt-injection.md`](./05-governance-safety-risk/conteudo/52-prompt-injection.md) |
| 5.3 | Risk Assessment and Ranking | [`53-avaliacao-riscos.md`](./05-governance-safety-risk/conteudo/53-avaliacao-riscos.md) |
| 5.4 | Human-in-the-Loop Checkpoints | [`54-hitl-checkpoints.md`](./05-governance-safety-risk/conteudo/54-hitl-checkpoints.md) |
| 5.5 | Architectural Controls for Compliance | [`55-controles-conformidade.md`](./05-governance-safety-risk/conteudo/55-controles-conformidade.md) |
| 5.6 | Bias Source Identification and Mitigation | [`56-bias-mitigacao.md`](./05-governance-safety-risk/conteudo/56-bias-mitigacao.md) |

### D6 — Stakeholder Communication and Lifecycle Management (7%)

| Obj | Tema | Arquivo local |
|-----|------|---------------|
| 6.1 | Unsupportable Commitments in Requirements and SLAs | [`61-compromissos-inviaveis.md`](./06-stakeholder-lifecycle/conteudo/61-compromissos-inviaveis.md) |
| 6.2 | Architecture Decision Records | [`62-architecture-decision-records.md`](./06-stakeholder-lifecycle/conteudo/62-architecture-decision-records.md) |
| 6.3 | Operational Handoff Completeness | [`63-handoff-operacional.md`](./06-stakeholder-lifecycle/conteudo/63-handoff-operacional.md) |

### D7 — Developer Productivity and Operational Enablement (8%)

| Obj | Tema | Arquivo local |
|-----|------|---------------|
| 7.1 | Packaging and Distributing Claude Code Workflows | [`71-packaging-workflows.md`](./07-developer-productivity-ops/conteudo/71-packaging-workflows.md) |
| 7.2 | Agent SDK and Claude Code Configuration | [`72-agent-sdk-config.md`](./07-developer-productivity-ops/conteudo/72-agent-sdk-config.md) |
| 7.3 | Accountability for AI-Generated Code | [`73-accountability-codigo-ia.md`](./07-developer-productivity-ops/conteudo/73-accountability-codigo-ia.md) |

---

## Hábitos de prova

1. Restrição **dura** (residência, compliance, irreversível) vence preferência de produto/plataforma.
2. Side effect + retry → **idempotency key**, não “prompt pedindo cuidado”.
3. Gate HITL só onde **reversibilidade/stakes** exigem — não em todo tool call.
4. Corrija a **causa** (wrapper, retrieval, tool, modelo), não o sintoma no log.
5. Zero-data-retention ≠ residência de dados.
6. Preferência de feature/hosting não anula obrigação regulatória.

---

## Fora de escopo / foco Professional

**Foco:** arquitetura de produção, trade-offs multi-superfície (API / Bedrock / Vertex / Foundry), integration reliability, evals, governança, handoff operacional, packaging Claude Code.

**Assumido de Foundations:** loop agentic básico, tools/MCP intro, CLAUDE.md/skills intro, structured output básico.

---

## Fontes

- Exam Guide EN: [`09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7.pdf`](./09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7.pdf)
- Exam Guide PT: [`09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md`](./09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
- [CCAR-P Learn v1.1](https://certprep.pratechlabs.com/claude/ccar-p-v2/learn/) · [Partner Academy path](https://anthropic-partners.skilljar.com/path/claude-certified-architect-professional)
- [docs.anthropic.com](https://docs.anthropic.com/) · [MCP](https://modelcontextprotocol.io/)
- Guias externos: [szymonpaluch CCAR-P](https://szymonpaluch.com/blog/posts/claude-certified-architect-professional) · [mudanças 7 dez](https://dev.to/firstprimal/the-claude-architect-professional-exam-changes-on-7-december-here-is-whats-different-3fc7)
- Módulo Foundations: [`../modulo-12-certificacao-architect-foundations/`](../modulo-12-certificacao-architect-foundations/)
