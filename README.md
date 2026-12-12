# POS — Engenharia de IA Aplicada

**Pedro Augusto** · [LinkedIn](https://www.linkedin.com/in/pedro-augusto-oliveira-ti/)

Repositório com exemplos práticos da pós-graduação **Engenharia de IA Aplicada (UNIPDS)**.

A trilha percorre fundamentos de ML e LLMs em JavaScript/TypeScript, embeddings, Neo4j e RAG; agentes com LangGraph, memória e guardrails; MCP e Agent Skills; UI/UX com Angular, OpenSpec, Cypress e Playwright; AI-Ops com CrewAI; gestão de projetos assistida por IA; arquitetura AI-First e multi-agent; fine-tuning e avaliação de modelos; segurança e governança; projeto integrador (capstone) com RAG e observabilidade; e preparação para as certificações **Claude Certified Architect — Foundations (CCAR-F)** e **Professional (CCAR-P)**.

## Módulo 1 — Fundamentos de IA e LLMs

**Docente:** [Erick Wendel](https://unipds.com.br/org-pos-ia/) · [GitHub](https://github.com/ErickWendel)

**O que você aprende:** partir do zero com ML no Node.js, consumir LLMs locais e na nuvem, gerar **embeddings** e montar pipelines de **busca semântica** e **RAG** com grafo.

| Exemplo | Pasta | Principais aprendizados |
|---------|-------|-------------------------|
| 1 | [`modulo-01-exemplo-1-training-model`](./modulo-01-exemplo-1-training-model/) | TensorFlow.js no servidor: tensores, modelo simples, treino/inferência |
| 2 | [`modulo-01-exemplo-2- e-commerce`](./modulo-01-exemplo-2-%20e-commerce/) | Recomendação em e-commerce com rede neural e front estático |
| 3 | [`modulo-01-exemplo-3-duck game`](./modulo-01-exemplo-3-duck%20game/) | Jogo Duck Hunt com detecção/ML no browser |
| 4 | [`modulo-01-exemplo-4-ollama`](./modulo-01-exemplo-4-ollama/) | API **Ollama** local (compatível OpenAI) via `curl` |
| 5 | [`modulo-01-exemplo-5-open router`](./modulo-01-exemplo-5-open%20router/) | Chamadas à API **OpenRouter** com variáveis de ambiente |
| 6 | [`modulo-01-exemplo-6-embeddings-neo4j`](./modulo-01-exemplo-6-embeddings-neo4j/) | Embeddings locais (Transformers.js) + indexação vetorial no **Neo4j** |
| 7 | [`modulo-01-exemplo-7-embeddings-rag-neo4j`](./modulo-01-exemplo-7-embeddings-rag-neo4j/) | **RAG** completo: retrieve no Neo4j + geração com LLM (LangChain + OpenRouter) |

**Competências do módulo:** fundamentos de ML em JS; integração com LLMs; vetorização; recuperação aumentada por contexto.

---

## Módulo 2 — LangGraph e agentes

**Docente:** [Erick Wendel](https://unipds.com.br/org-pos-ia/) · [GitHub](https://github.com/ErickWendel)

**O que você aprende:** construir **agentes com estado**, memória persistente, guardrails, consultas em grafo e análise multimodal de documentos.

| Exemplo | Pasta | Principais aprendizados |
|---------|-------|-------------------------|
| 1 | [`modulo-02-exemplo-1-langgraph-medical-appointment`](./modulo-02-exemplo-1-langgraph-medical-appointment/) | Agente **LangGraph** para agendamento médico (intenções, tools, multi-nó) |
| 2 | [`modulo-02-exemplo-2-song-highlights`](./modulo-02-exemplo-2-song-highlights/) | Memória conversacional com **checkpointer** e recomendação musical |
| 3 | [`modulo-02-exemplo-3-safe-guard`](./modulo-02-exemplo-3-safe-guard/) | **Prompt injection**, perfis de acesso e guardrails |
| 4 | [`modulo-02-exemplo-4-neo4j-students`](./modulo-02-exemplo-4-neo4j-students/) | **Text-to-Cypher** com LangGraph sobre dados de alunos no Neo4j |
| 5 | [`modulo-02-exemplo-5-doc-analysis`](./modulo-02-exemplo-5-doc-analysis/) | Q&A **multimodal** em PDF (LangGraph + Fastify + visão) |

**Competências do módulo:** grafos de agentes; persistência de estado; segurança em LLMs; integração banco de grafos + LLM.

---

## Módulo 3 — MCP na prática

**Docente:** [Erick Wendel](https://unipds.com.br/org-pos-ia/) · API de referência: [nodejs-fastify-mongodb-crud](https://github.com/ErickWendel/nodejs-fastify-mongodb-crud)

**O que você aprende:** conectar agentes a ferramentas externas via **Model Context Protocol (MCP)**, criar servidores, integrar APIs legadas e aplicar **autenticação e rate limiting**.

| Exemplo | Pasta | Principais aprendizados |
|---------|-------|-------------------------|
| 1 | [`modulo-03-exemplo-1-mcp-tools`](./modulo-03-exemplo-1-mcp-tools/) | Agente **LangGraph** consumindo **tools MCP** (pipeline de dados) |
| 2 | [`modulo-03-exemplo-2-google-trends-agent`](./modulo-03-exemplo-2-google-trends-agent/) | Agente com **Google Trends** + structured outputs |
| 3 | [`modulo-03-exemplo-3-dev-instructions-events`](./modulo-03-exemplo-3-dev-instructions-events/) | **Dev instructions**, agents customizados e MCP Playwright |
| 4 | [`modulo-03-exemplo-4-skills`](./modulo-03-exemplo-4-skills/) | **Agent Skills** ([skills.sh](https://www.skills.sh/)): browser, FFmpeg — ver [`sample-video-ffmpeg`](./modulo-03-exemplo-4-skills/sample-video-ffmpeg/) |
| 5 | [`modulo-03-exemplo-5-server-mcp`](./modulo-03-exemplo-5-server-mcp/) | Criar **servidor MCP do zero** (criptografia AES-256-CBC) |
| 6 | [`modulo-03-exemplo-6-mcp-integration-api`](./modulo-03-exemplo-6-mcp-integration-api/) | **API legada** (Fastify + MongoDB) exposta como MCP |
| 7 | [`modulo-03-exemplo-7-security-auth-mcp`](./modulo-03-exemplo-7-security-auth-mcp/) | **Auth**, role/departamento, service token, **rate limit** e anti-DDoS |
| 8 | [`modulo-03-exemplo-8-publish-mcp`](./modulo-03-exemplo-8-publish-mcp/) | **Publicar MCP** no Verdaccio (privado) e no **npm público** (`@gorgan/customers-mcp`); consumir no Cursor via `customers-mcp-public` |
| 9 | [`modulo-03-exemplo-9-mcp-langchain`](./modulo-03-exemplo-9-mcp-langchain/) | **LangChain + MCP**: `MultiServerMCPClient` conecta `@gorgan/customers-mcp` (ex. 8) e filesystem; agente LangGraph com OpenRouter e LangSmith Studio |

**Competências do módulo:** protocolo MCP; tools/resources/prompts; adaptação de sistemas legados; segurança em integrações agenticas; empacotamento e distribuição via npm; **ponte MCP → LangChain** para agentes com tool calling.

### Fluxo de publicação do MCP (Exemplo 8)

O exemplo 8 fecha o arco do Módulo 3: o mesmo servidor MCP dos exemplos 6 e 7 vira um **pacote npm** instalável com `npx`, sem clonar o repositório.

```
Código MCP (ex. 6/7)
        ↓
package.json (bin, files, publishConfig)
        ↓
Registry privado (Verdaccio :4873)  →  npm run release:private
        ↓
Registry público (npmjs.org)        →  npm run release:public
        ↓
Cursor (.cursor/mcp.json)            →  customers-mcp-public
        ↓
Agente chama tools (list/create/get/update/delete)
```

| Etapa | Comando / artefato | Resultado |
|-------|-------------------|-----------|
| API legada | `modulo-03-exemplo-7-security-auth-mcp/legacy-api/start-docker.cmd` | `SERVICE_TOKEN` em `http://127.0.0.1:9999` |
| Registry privado | `npm run registry:start` + `registry:setup` + `release:private` | `@pedroaugusto/customers-mcp` no Verdaccio |
| Registry público | `npm run release:public` | [`@gorgan/customers-mcp`](https://www.npmjs.com/package/@gorgan/customers-mcp) no npmjs.org |
| Validação | `npm run validate:e2e` | CRUD completo via `npx` |
| Cursor | `scripts/start-public-mcp.mjs` | MCP conectado com 5 tools |

### Fluxo LangChain + MCP (Exemplo 9)

O exemplo 9 fecha o arco **MCP → agente**: o pacote publicado no exemplo 8 deixa de ser consumido só pelo Cursor e passa a ser **tool do LangChain**, orquestrado por um grafo LangGraph com LLM.

```
Pacote MCP publicado (ex. 8) — @gorgan/customers-mcp
        ↓
Launcher local (start-public-mcp.mjs) — stdio + SERVICE_TOKEN da API :9999
        ↓
@langchain/mcp-adapters (MultiServerMCPClient)
        ↓
LangChain Tools (create_customer, list_customers, … + filesystem em data/)
        ↓
createAgent() + OpenRouter (tool calling)
        ↓
LangGraph (graph multiple_mcp_tools) — Studio / API / CLI
        ↓
LLM executa CRUD real na API legada e retorna resultado ao usuário
```

| Etapa | Comando / artefato | Resultado |
|-------|-------------------|-----------|
| API legada | `modulo-03-exemplo-7-security-auth-mcp/legacy-api/start-docker.cmd` | Token para o MCP customers |
| Conexão MCP | `npm run validate:mcp-tools` | ~19 tools (5 customers + filesystem) |
| Agente completo | `npm run validate:langgraph` | 10× `create_customer` + `list_customers` |
| LangGraph Studio | `npm run langgraph:serve` | Chat em `smith.langchain.com/studio?baseUrl=http://localhost:2024` |

Detalhes da integração (camadas, diagrama, troubleshooting): [`modulo-03-exemplo-9-mcp-langchain/README.md`](./modulo-03-exemplo-9-mcp-langchain/README.md).

---

## Módulo 4 — Agentes autônomos

**Docente:** [Weslley Araújo](https://weslley.io) · [GitHub `wellwelwel`](https://github.com/wellwelwel) (autor principal do material oficial de agentes)

**O que você aprende:** definir agentes por **contratos** (YAML em Markdown), runtime Python com ciclo perceber→planejar→agir→avaliar, padrões cognitivos (ReAct, Plan-Execute, Reflection), adapters e evals.

| Exemplo | Pasta | Principais aprendizados |
|---------|-------|-------------------------|
| 1 | [`modulo-04-exemplo-1-agente-ia-contratos`](./modulo-04-exemplo-1-agente-ia-contratos/) | **Contratos de agente** (`agent.md`, `skills.md`, `rules.md`); runtime Python com ciclo perceber→planejar→agir→avaliar |
| 2 | [`modulo-04-exemplo-2-runtime`](./modulo-04-exemplo-2-runtime/) | **Por dentro do runtime** — 6 módulos Python (`contratos`, `ciclo`, `planejador`, `ferramentas`, `executor`, `telemetria`); trace → código; `monitor-agent` com telemetria completa |
| 3 | [`modulo-04-exemplo-3-observabilidade`](./modulo-04-exemplo-3-observabilidade/) | **Observabilidade em 4 níveis** — `trace-analyzer`, comando `analisar`, `analise-agente.md`; planejador `auto`/`llm`; ferramentas determinísticas |
| 4 | [`modulo-04-exemplo-4-tipos-agentes-e-projetos`](./modulo-04-exemplo-4-tipos-agentes-e-projetos/) | **Tipos de agente** — `backlog-decomposer` (`goal_oriented`), modos `interactive` / `autonomous`, contract-driven development ([aula06 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo04-agentes-autonomos/aula06-tipos-agentes-e-projetos)) |
| 5 | [`modulo-04-exemplo-5-arquiteturas-cognitivas`](./modulo-04-exemplo-5-arquiteturas-cognitivas/) | **Arquiteturas cognitivas** — `--arquitetura react`, campo `raciocínio` no trace, contratos em `architectures/` ([aula07 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo04-agentes-autonomos/aula07-arquiteturas-cognitivas)) |
| 6 | [`modulo-04-exemplo-6-plan-execute-e-reflection`](./modulo-04-exemplo-6-plan-execute-e-reflection/) | **Plan-Execute e Reflection** — `--arquitetura plan_execute` / `reflect`, `critic.md`, autocritica antes de finalizar ([aula08 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo04-agentes-autonomos/aula08-plan-execute-e-reflection)) |
| 7 | [`modulo-04-exemplo-7-evals-e-frameworks-mercado`](./modulo-04-exemplo-7-evals-e-frameworks-mercado/) | **Evals e frameworks de mercado** — dataset + eval suite YAML, `benchmark`/`comparar`, relatórios `report.md` e equivalências LangChain/LangGraph ([aula09 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo04-agentes-autonomos/aula09-evals-e-frameworks-mercado)) |
| 8 | [`modulo-04-exemplo-8-de-mock-para-real`](./modulo-04-exemplo-8-de-mock-para-real/) | **De mock para real** — padrão Adapter, `tipo_implementacao: rest` no contrato, `rest_adapter.py`, API local FastAPI; mock e REST no mesmo agente ([aula10 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo04-agentes-autonomos/aula10-de-mock-para-real)) |
| 9 | [`modulo-04-exemplo-9-database-e-mcp`](./modulo-04-exemplo-9-database-e-mcp/) | **Database, segurança e MCP** — `db_adapter.py`, `mcp_adapter.py`, SQLite (`seed_logs.py`), MCP stdio (`mcp/server.py`); 6 tools com 4 adapters (REST + database + MCP + mock); políticas e hooks; E2E validado (`trace_id` `97117d352739`) ([aula11 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo04-agentes-autonomos/aula11-database-e-mcp)) |
| 10 | [`modulo-04-exemplo-10-tool-selection-eval`](./modulo-04-exemplo-10-tool-selection-eval/) | **Tool selection eval** — dataset com gabarito (`tool_selection_cases.json`), 4 métricas + suites v1/v2/LLM, CLI `tool-eval`/`tool-eval-comparar`; padrao/reflect **87,5%** com LLM; refinamento de `skills.md` ([aula12 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo04-agentes-autonomos/aula12-tool-selection-eval)) |
| 11 | [`modulo-04-exemplo-11-agente-que-lembra`](./modulo-04-exemplo-11-agente-que-lembra/) | **Agente Que Lembra** — material base UNIPDS adaptado para o padrao pos-unipds-IA |
| 12 | [`modulo-04-exemplo-12-embeddings-reflexao-evolutiva`](./modulo-04-exemplo-12-embeddings-reflexao-evolutiva/) | **Embeddings Reflexao Evolutiva** — `embedding_adapter.py` (indexar/buscar/reindexar), memória contextual via OpenRouter, `reflection.md` + `reflection_store/`, lazy reindex; validação local com SQLite (`validar_execucao_embeddings.py`, sim ≥ 0,7) ([aula14 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo04-agentes-autonomos/aula14-embeddings-reflexao-evolutiva)) |
| 13 | [`modulo-04-exemplo-13-evals-memoria`](./modulo-04-exemplo-13-evals-memoria/) | **Evals de memória** — `memory_eval.py`, `MEMORY_DISABLED=1`, dataset `memory_impact_cases.json`, 6 métricas, comparação com vs sem memória; **fechamento da Unidade 4** ([aula15 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo04-agentes-autonomos/aula15-evals-memoria)) |

**Competências do módulo:** agentes orientados a contratos; planejamento com LLM (OpenRouter); ferramentas reais (git + GitHub API); **observabilidade** (trace, KPIs, análise automatizada); **tipos de agente** (task_based, interactive, goal_oriented, autonomous) e decomposição de backlog; **arquiteturas cognitivas** (ReAct, Plan-Execute, Reflection); **evals** mensuráveis; **padrão Adapter** (REST, database, MCP declarados no contrato, secrets no `.env`).

---

## Módulo 5 — Ferramentas de IA para UI e UX

**Docente:** [Álvaro Camillo](https://www.linkedin.com/in/alvarocamillont) (GDE Angular · disciplina *AI Tools for UX and UI*)

**O que você aprende:** aplicar IA como camada de engenharia no ciclo de produto — refinamento de requisitos, prototipação, OpenSpec spec-driven, Cypress E2E, Playwright MCP e **Genkit Flows + Zod** em produto Angular.

| Exemplo | Pasta | Principais aprendizados |
|---------|-------|-------------------------|
| 1 | [`modulo-05-exemplo-1-discovery-refinement`](./modulo-05-exemplo-1-discovery-refinement/) | **Discovery e refinamento AI-First** — prompts versionados, edge cases, Mermaid, data sanitizer, backlog; critérios UNIPDS ✅ ([modulo-01 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo05-ferramentas-de-IA-para-UI-UX/modulo-01)) |
| 2 | [`modulo-05-exemplo-2-prototyping-ui`](./modulo-05-exemplo-2-prototyping-ui/) | **Prototyping UI** — app **Angular 21** Pix Agendado a partir das specs do Ex. 1; Figma/Stitch → componentes; critérios UNIPDS ✅ ([modulo-02 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo05-ferramentas-de-IA-para-UI-UX/modulo-02)) |
| 3 | [`modulo-05-exemplo-3-openspec-cfp`](./modulo-05-exemplo-3-openspec-cfp/) | **OpenSpec + CFP** — monorepo `cfp-platform` (Nx + Angular + NestJS), fluxo propose/apply/archive; critérios UNIPDS ✅ ([modulo-03 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo05-ferramentas-de-IA-para-UI-UX/modulo-03/cfp-platform)) |
| 4 | [`modulo-05-exemplo-4-cypress-openspec`](./modulo-05-exemplo-4-cypress-openspec/) | **Cypress + OpenSpec** — E2E spec-driven com Cypress 15, `cy.prompt()` e Cypress Cloud no `cfp-platform` ✅ ([modulo-04 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo05-ferramentas-de-IA-para-UI-UX/modulo-04)) |
| 5 | [`modulo-05-exemplo-5-playwright-mcp`](./modulo-05-exemplo-5-playwright-mcp/) | **Playwright MCP** — agentes planner/generator/healer para automação E2E no `cfp-platform` ✅ ([modulo-04 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo05-ferramentas-de-IA-para-UI-UX/modulo-04)) |
| 6 | [`modulo-05-exemplo-6-brag-bot`](./modulo-05-exemplo-6-brag-bot/) | **BragBot + Genkit** — **Flows + Zod**, **Micro-BFF** full-stack (`POST /api/brag` + HttpClient), OpenRouter/Gemini, Genkit UI; encerra Módulo 5 ✅ ([modulo-05 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo05-ferramentas-de-IA-para-UI-UX/modulo-05/brag-bot)) |

**Competências do módulo:** engenharia de prompts estruturados; refinamento técnico de requisitos; OpenSpec spec-driven; E2E com Cypress (`cy.prompt`) e Playwright MCP; **Genkit Flows + schemas Zod** para IA em produto Angular (BragBot).

---

## Módulo 6 — AI-Ops e Engenharia Agêntica (Nexus)

**Docente:** [Camilla Martins](https://unipds.com.br/org-pos-ia/) (GDE Cloud · slides do Nexus: *Professora: Camilla Martins*)

**O que você aprende:** aplicar agentes CrewAI em operações de plataforma — compliance, IaC, Kubernetes, troubleshooting, DevSecOps, FinOps e orquestração hierárquica de incidentes.

| Exemplo | Pasta | Principais aprendizados |
|---------|-------|-------------------------|
| 1 | [`modulo-06-exemplo-1-aiops-foundation`](./modulo-06-exemplo-1-aiops-foundation/) | **Nexus AI-Ops** — Labs 1–12 + **M13 stack local** (Docker, Minikube, LocalStack, Streamlit, **Ollama GPU offline**): Foundation, IaC Copilot, K8s GitOps, ReAct self-healing, AIOps preditivo, ChatOps, DevSecOps (Trivy), CI/CD Copilot, FinOps ($325/mês), RAG Runbooks, Guardrails K8s, Projeto Final hierárquico ([modulo06 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo06-aiops-engenharia-agentica)) |

**Competências do módulo:** IA consultiva em operações; engenharia agêntica com CrewAI; policy RAG e governança; IaC Copilot; troubleshooting ReAct; AIOps preditivo; ChatOps com human-in-the-loop; orquestração multiagente.

---

## Módulo 7 — Ferramentas de IA para Gestão de Projetos (RouteWise)

**Docente:** [Ahirton Lopes](https://unipds.com.br/org-pos-ia/) · **PM AI Toolkit** ([resumo da disciplina](./modulo-07-exemplo-1-planejamento-e-escopo/docs/RESUMO_PROXIMA_AULA.md))

**O que você aprende:** aplicar IA no ciclo de gestão de projetos — de transcrições de discovery a backlog estruturado no Jira, priorização, cronograma, estimativas, riscos, reuniões, status reports, governança e portfolio/OKRs. Caso de estudo: **RouteWise** (gestão de frota logística).

| Exemplo | Pasta | Principais aprendizados |
|---------|-------|-------------------------|
| 1 | [`modulo-07-exemplo-1-planejamento-e-escopo`](./modulo-07-exemplo-1-planejamento-e-escopo/) | **RouteWise** — Requirements Copilot (transcrição → INVEST/Gherkin → Jira); priorização RICE/WSJF; What-If; PERT/Monte Carlo; riscos; status reports; NL to Workflow; boards/comunicação; portfólio/OKRs; Danger.js — **11 relatórios didáticos** em `docs/` ([modulo-01 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo07-ferramentas-de-ia-para-gestao-de-projetos/modulo-01-planejamento-e-escopo)) |
| 2 | [`modulo-07-exemplo-pratico-guardiao-familia`](./modulo-07-exemplo-pratico-guardiao-familia/) | **Guardião Família** — caso real [guardiaofamilia](https://github.com/orgs/guardiaofamilia): planejamento 6M (RICE/WSJF, Monte Carlo), **board v2** com **272 tasks** (24 épicos, 13 sprints), refinamento por task, import GraphQL no [GitHub Project #2](https://github.com/orgs/guardiaofamilia/projects/2), **[dashboard HTML](https://pedroaugustogti.github.io/pos-unipds-IA/modulo-07-exemplo-pratico-guardiao-familia/docs/02-criacao-board/08-board/backlog-dashboard.html)** offline (Kanban + filtros) e **8 agentes criadores + 8 revisores** com CrewAI e sync de board → PR |

**Competências do módulo:** engenharia de requisitos assistida por IA; INVEST e Gherkin; backlog e governança no Jira; priorização e forecast; riscos e AIOps; status reports multi-audiência; automação de boards e comunicação; alinhamento portfólio/OKRs; pipeline **PM AI Toolkit** (10 módulos UNIPDS); **board v2 GitHub** com populate GraphQL; **agentes autônomos** (skills, orquestrador, CrewAI) operando backlog real.

Resumo da próxima aula: [`modulo-07-exemplo-1-planejamento-e-escopo/docs/RESUMO_PROXIMA_AULA.md`](./modulo-07-exemplo-1-planejamento-e-escopo/docs/RESUMO_PROXIMA_AULA.md)

Relatórios didáticos (índice completo): [`modulo-07-exemplo-1-planejamento-e-escopo/README.md`](./modulo-07-exemplo-1-planejamento-e-escopo/README.md)

Exemplo prático Guardião Família: [`modulo-07-exemplo-pratico-guardiao-familia/README.md`](./modulo-07-exemplo-pratico-guardiao-familia/README.md) · **[Dashboard HTML (272 tasks)](https://pedroaugustogti.github.io/pos-unipds-IA/modulo-07-exemplo-pratico-guardiao-familia/docs/02-criacao-board/08-board/backlog-dashboard.html)** · Board: [`docs/02-criacao-board/`](./modulo-07-exemplo-pratico-guardiao-familia/docs/02-criacao-board/README.md) · Agentes: [`10-agents/`](./modulo-07-exemplo-pratico-guardiao-familia/docs/02-criacao-board/10-agents/README.md)

---

## Módulo 8 — Arquitetura de Sistemas com IA (TrialForge)

**Docente:** [Ahirton Lopes](https://unipds.com.br/org-pos-ia/) · **AI Architecture Toolkit** (canvases e checklists do módulo)

**O que você aprende:** projetar arquiteturas **AI-First** de ponta a ponta — do canvas de decisão à implementação de agentes únicos, sistemas multi-agent, padrões específicos (gateway, RAG, HITL) e stack **enterprise** (tiering, eval gates, guardrails, observabilidade). Caso de estudo: **TrialForge**.

| Exemplo | Pasta | Principais aprendizados |
|---------|-------|-------------------------|
| 1 | [`modulo-08-exemplo-1-fundamentos-ai-first`](./modulo-08-exemplo-1-fundamentos-ai-first/) | **Fundamentos AI-First** — AI Architecture Decision Canvas, `decision_framework_tool.py` e arquiteturas de referencia ([modulo-01 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo08-arquitetura-de-sistemas-com-ia/modulo-01-fundamentos-ai-first)) |
| 2 | [`modulo-08-exemplo-2-single-agent`](./modulo-08-exemplo-2-single-agent/) | **Single Agent** — anatomia do agente, ReAct loop, tool schemas e `react_agent_prototype.py` ([modulo-02 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo08-arquitetura-de-sistemas-com-ia/modulo-02-single-agent)) |
| 3 | [`modulo-08-exemplo-3-multi-agent`](./modulo-08-exemplo-3-multi-agent/) | **Multi-Agent** — fronteiras, filas de mensagens e seletor de orquestracao ([modulo-03 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo08-arquitetura-de-sistemas-com-ia/modulo-03-multi-agent)) |
| 4 | [`modulo-08-exemplo-4-padroes-ai-especificos`](./modulo-08-exemplo-4-padroes-ai-especificos/) | **Padroes AI** — gateway, RAG pattern selector, HITL e roteamento ([modulo-04 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo08-arquitetura-de-sistemas-com-ia/modulo-04-padroes-ai-especificos)) |
| 5 | [`modulo-08-exemplo-5-arquitetura-enterprise`](./modulo-08-exemplo-5-arquitetura-enterprise/) | **Arquitetura Enterprise** — model tiering, eval gates, guardrails e observabilidade ([modulo-05 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo08-arquitetura-de-sistemas-com-ia/modulo-05-arquitetura-enterprise)) |
| prático | [`modulo-08-exemplo-pratico-guardiao-familia-agents`](./modulo-08-exemplo-pratico-guardiao-familia-agents/) | **Agents Guardião Família** — gateway de eventos, supervisor/workers, qa-author×qa-gate, HITL (merge/blocker/alto risco), handoff e relatório de operação |

**Competências do módulo:** decisão arquitetural AI-First; prototipação de agentes ReAct; orquestração multi-agent; gateway e padrões RAG/HITL; tiering de modelos; eval gates e guardrails; observabilidade e deployment enterprise.

Relatórios didáticos: cada exemplo em `docs/RELATORIO_DIDATICO_AULA.md`.

---

## Módulo 9 — Processamento de Dados e Fine-Tuning (Amplitude Seguros)

**Docente:** [Ahirton Lopes](https://unipds.com.br/org-pos-ia/) · **Fine-Tuning Toolkit** (companions, model cards e Colabs do módulo)

**O que você aprende:** decidir **quando fine-tunar**, preparar datasets com privacidade, treinar via API e **LoRA/PEFT**, avaliar modelos (harness, A/B, NPV) e fechar o ciclo com o **projeto final Amplitude Seguros**. No Guardião Família o veredito é **RAG + prompt**; o fine-tuning prático ficou no dataset da aula.

| Exemplo | Pasta | Principais aprendizados |
|---------|-------|-------------------------|
| 1 | [`modulo-09-exemplo-1-decision-framework`](./modulo-09-exemplo-1-decision-framework/) | **Decision Framework** — quando fine-tunar, zoo de técnicas e casos Amplitude. No Guardião, o gate fecha treino de código/API/views ([aplicação](./modulo-09-exemplo-1-decision-framework/docs/exemplo_real/01-guardiao/aplicacao.md)) ([modulo-01 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo09-processamento-de-dados-e-fine-tuning-de-modelos/modulo-01-decision-framework)) |
| 2 | [`modulo-09-exemplo-2-preparacao-datasets`](./modulo-09-exemplo-2-preparacao-datasets/) | **Preparação de datasets** — limpeza, PII e JSONL da aula. No Guardião: corpus (fluxos, API, back-office) e runner Appium de `parent.create_account` ([exemplo real](./modulo-09-exemplo-2-preparacao-datasets/docs/exemplo_real/README.md)) ([modulo-02 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo09-processamento-de-dados-e-fine-tuning-de-modelos/modulo-02-preparacao-datasets)) |
| 3 | [`modulo-09-exemplo-3-fine-tuning-via-api`](./modulo-09-exemplo-3-fine-tuning-via-api/) | **Fine-tuning via API** — job Vertex no projeto `fine-tuning-via-api`, 200 exemplos Auto+Saúde, `JOB_STATE_SUCCEEDED` em 3 h 27 min. Comparação in-sample: modelo ajustado 20/20 JSON, `gemini-2.5-flash` 0/20 (responde em prosa) ([evidência](./modulo-09-exemplo-3-fine-tuning-via-api/docs/exemplo_real/03-evidencia/job.md)) ([modulo-03 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo09-processamento-de-dados-e-fine-tuning-de-modelos/modulo-03-fine-tuning-via-api)) |
| 4 | [`modulo-09-exemplo-4-lora-e-peft`](./modulo-09-exemplo-4-lora-e-peft/) | **LoRA e PEFT** — full FT vs adapter. No Guardião a skill versionada ocupa o lugar do adapter ([aplicação](./modulo-09-exemplo-4-lora-e-peft/docs/exemplo_real/01-guardiao/aplicacao.md)) ([modulo-04 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo09-processamento-de-dados-e-fine-tuning-de-modelos/modulo-04-lora-e-peft)) |
| 5 | [`modulo-09-exemplo-5-avaliacao-modelos`](./modulo-09-exemplo-5-avaliacao-modelos/) | **Avaliação de modelos** — harness, A/B, overfitting e NPV. No Guardião o checklist mede retrieval e contrato de saída ([aplicação](./modulo-09-exemplo-5-avaliacao-modelos/docs/exemplo_real/01-guardiao/aplicacao.md)) ([modulo-05 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo09-processamento-de-dados-e-fine-tuning-de-modelos/modulo-05-avaliacao-modelos)) |
| 6 | [`modulo-09-exemplo-6-projeto-final`](./modulo-09-exemplo-6-projeto-final/) | **Projeto final** — assistente Amplitude, escala e verificação. No Guardião escala o corpus e o prompt, sem treinar o monorepo ([aplicação](./modulo-09-exemplo-6-projeto-final/docs/exemplo_real/01-guardiao/aplicacao.md)) ([modulo-06 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo09-processamento-de-dados-e-fine-tuning-de-modelos/modulo-06-projeto-final)) |

**Competências do módulo:** decision framework de fine-tuning; preparação e limpeza de datasets; PII scrubbing; fine-tuning via API; LoRA/PEFT; evaluation harness; escala e verificação de modelo em produção.

**Feitos:** cada `docs/exemplo_real/` separa aula e Guardião (`01-guardiao/`, e no Ex.2/Ex.3 também corpus, Appium, Amplitude e evidência). O job publicado está em `gs://fine-tuning-via-api-amplitude/m3-amplitude-auto-saude-200.jsonl` (base `gemini-2.5-flash`, 3 épocas). A chave da conta de serviço fica fora do Git.

---

## Módulo 10 — Segurança e Governança em IA

**Docente:** [Jéssica Costa](https://unipds.com.br/org-pos-ia/) · material oficial: [commit `Modulo/seguranca governanca`](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/commits?author=JessicaIta) (`JessicaIta`)

**O que você aprende:** responsabilidade humana em sistemas de IA, segurança de dados e o custo de operar, falhar e governar.

| Exemplo | Pasta | Principais aprendizados |
|---------|-------|-------------------------|
| 1 | [`modulo-10-exemplo-1-aspectos-humanos-eticos`](./modulo-10-exemplo-1-aspectos-humanos-eticos/) | **Aspectos humanos e éticos** — estudo de caso de responsabilidade. No Guardião o ato irreversível para no HITL ([aplicação](./modulo-10-exemplo-1-aspectos-humanos-eticos/docs/exemplo_real/01-guardiao/aplicacao.md)) ([modulo4 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo10-seguranca-governanca-ia/modulo4-aspectos-humanos-eticos)) |
| 2 | [`modulo-10-exemplo-2-seguranca-dados`](./modulo-10-exemplo-2-seguranca-dados/) | **Segurança de dados** — manual e demonstração de injeção indireta. No Guardião o trecho do RAG não vira instrução ([aplicação](./modulo-10-exemplo-2-seguranca-dados/docs/exemplo_real/01-guardiao/aplicacao.md)) ([modulo5 UNIPDS](https://github.com/unipds-engenharia-de-ia-aplicada/engenharia-de-software-com-ia-aplicada/tree/main/modulo10-seguranca-governanca-ia/modulo5-seguranca-dados)) |
| 3 | [`modulo-10-exemplo-3-custo-financeiro`](./modulo-10-exemplo-3-custo-financeiro/) | **Custo financeiro** — operação, incidente e controle. No Guardião o teto de tentativas e o HITL entram no orçamento do ticket ([aplicação](./modulo-10-exemplo-3-custo-financeiro/docs/exemplo_real/01-guardiao/aplicacao.md)) |

**Competências do módulo:** aspectos humanos e éticos; segurança de dados; prompt injection; custo de operar e governar IA.

---

## Módulo 11 — Projeto Integrador (Capstone AI Researcher)

**Docente / mentoria:** [Álvaro Camillo](https://www.linkedin.com/in/alvarocamillont) (Capstone no programa UNIPDS) · repos: [fork](https://github.com/pedroaugustogti/capstone-project-ai-researcher) · [upstream](https://github.com/unipds-engenharia-de-ia-aplicada/capstone-project-ai-researcher)

**O que você aprende:** construir ponta a ponta o **AI Researcher** — chatbot de investimentos com RAG CVM, julgamento de contexto, fallback web, MCP, frontend Angular e observabilidade no GCP.

**Repos (fork pessoal):** [`pedroaugustogti/capstone-project-ai-researcher`](https://github.com/pedroaugustogti/capstone-project-ai-researcher) · **upstream UNIPDS:** [`capstone-project-ai-researcher`](https://github.com/unipds-engenharia-de-ia-aplicada/capstone-project-ai-researcher) · seed: [`ai-researcher-seed`](https://github.com/unipds-engenharia-de-ia-aplicada/ai-researcher-seed)

**Produção (2026-11-12):** [Hosting](https://ai-researcher-cap-pedro.web.app) + [Cloud Run API](https://ai-researcher-api-xsjfcd5t3a-uc.a.run.app) · GCP `ai-researcher-cap-pedro` · `capstone:check` **11/11** (Langfuse v2, Grafana SA, WIF/Actions).

| Exemplo | Pasta | Principais aprendizados |
|---------|-------|-------------------------|
| 1 | [`modulo-11-exemplo-1-setup-deploy-inicial`](./modulo-11-exemplo-1-setup-deploy-inicial/) | **Setup e deploy inicial** — CLAUDE.md, GCP, Actions, corpus CVM, walking skeleton (aulas 1–7). No Guardião: skeleton MCP + HITL ([aplicação](./modulo-11-exemplo-1-setup-deploy-inicial/docs/exemplo_real/01-guardiao/aplicacao.md)) |
| 2 | [`modulo-11-exemplo-2-orquestracao-cognitiva`](./modulo-11-exemplo-2-orquestracao-cognitiva/) | **Orquestração cognitiva** — pgvector, retrieve/grade, Serper, guard do loop, answer SSE (aulas 8–13). No Guardião: retrieve não vira instrução ([aplicação](./modulo-11-exemplo-2-orquestracao-cognitiva/docs/exemplo_real/01-guardiao/aplicacao.md)) |
| 3 | [`modulo-11-exemplo-3-qualidade-resiliencia-mcp`](./modulo-11-exemplo-3-qualidade-resiliencia-mcp/) | **Qualidade, resiliência e MCP** — testes sem rede, circuit breaker, erros, servidor MCP (aulas 14–17). No Guardião: MCP role-based do M8 ([aplicação](./modulo-11-exemplo-3-qualidade-resiliencia-mcp/docs/exemplo_real/01-guardiao/aplicacao.md)) |
| 4 | [`modulo-11-exemplo-4-frontend`](./modulo-11-exemplo-4-frontend/) | **Frontend** — chat streaming, painel do grafo, disclaimer e E2E no CI (aulas 18–21). No Guardião: UI não esconde HITL ([aplicação](./modulo-11-exemplo-4-frontend/docs/exemplo_real/01-guardiao/aplicacao.md)) |
| 5 | [`modulo-11-exemplo-5-observabilidade-producao`](./modulo-11-exemplo-5-observabilidade-producao/) | **Observabilidade e produção** — Langfuse, budget/rate limit, README e teardown GCP (aulas 22–24). No Guardião: orçamento do ticket ([aplicação](./modulo-11-exemplo-5-observabilidade-producao/docs/exemplo_real/01-guardiao/aplicacao.md)) |
| prático | [`modulo-11-exemplo-pratico-automacao-capstone`](./modulo-11-exemplo-pratico-automacao-capstone/) | **Automação + evidências + deploy** — pré-req P0–P9, 24 aulas, Hosting/Run, check 11/11 · [README](./modulo-11-exemplo-pratico-automacao-capstone/README.md) · [status](./modulo-11-exemplo-pratico-automacao-capstone/docs/STATUS_PREREQUISITOS.md) · [mapa](./modulo-11-exemplo-pratico-automacao-capstone/docs/MAPA_AUTOMACAO.md) |

**Competências do módulo:** RAG corretivo; pgvector/HNSW; LangGraph.js; MCP; Cloud Run + WIF; frontend com streaming; observabilidade e custo.

Automação e evidências do capstone: [`modulo-11-exemplo-pratico-automacao-capstone`](./modulo-11-exemplo-pratico-automacao-capstone/).

---

## Módulo 12 — Claude Certified Architect Foundations (CCAR-F)

**Docente UNIPDS:** não aplicável — trilha de preparação para certificação **Anthropic** (estudo independente neste repo).  
**Referências:** [Partner Academy / Exam Guide](https://anthropic-partners.skilljar.com/claude-certified-architect-foundations-certification) · [CertPrep CCAR-F](https://certprep.pratechlabs.com/claude/ccar-f/learn/)

**O que você aprende:** preparar a certificação **CCAR-F** com foco em arquitetura agentic, Claude Code, prompt engineering, design de tools/MCP e gestão de contexto/confiabilidade.

| Domínio | Pasta | Principais aprendizados |
|---------|-------|-------------------------|
| D1 Agentic Architecture & Orchestration | [`1-agentic-architecture-orchestration`](./modulo-12-certificacao-architect-foundations/1-agentic-architecture-orchestration/) | Agent loop, orquestração hub-spoke, subagentes, HITL, hooks do Agent SDK, decomposição, sessões |
| D3 Claude Code Configuration & Workflows | [`2-claude-code-configuration-workflows`](./modulo-12-certificacao-architect-foundations/2-claude-code-configuration-workflows/) | CLAUDE.md, permissões, Skills, hooks, CI/headless, workflows no repositório |
| D4 Prompt Engineering & Structured Output | [`3-prompt-engineering-structured-output`](./modulo-12-certificacao-architect-foundations/3-prompt-engineering-structured-output/) | Técnicas de prompt, saídas estruturadas, tool_choice, consistência |
| D2 Tool Design & MCP Integration | [`4-tool-design-mcp-integration`](./modulo-12-certificacao-architect-foundations/4-tool-design-mcp-integration/) | Schemas de tools, least privilege, MCP client/server, autenticação |
| D5 Context Management & Reliability | [`5-context-management-reliability`](./modulo-12-certificacao-architect-foundations/5-context-management-reliability/) | Janela de contexto, caching, retries/backoff, falhas e degradação |
| Resumo e simulados | [`6-resumo-e-simulados`](./modulo-12-certificacao-architect-foundations/6-resumo-e-simulados/) | Cheat sheet, revisão e simulados cronometrados |
| Certificado | [`7-certificado`](./modulo-12-certificacao-architect-foundations/7-certificado/) | Credencial CCAR-F (PDF / artefatos) |

**Competências do módulo:** projetar e operar agentes Claude em produção na profundidade Foundations; cruzar Exam Guide / Partner Academy com exercícios locais.

---

## Módulo 13 — Claude Certified Architect Professional (CCAR-P)

**Docente UNIPDS:** não aplicável — trilha de preparação para certificação **Anthropic** (estudo independente neste repo).  
**Referências:** Exam Guide em [`09-certificado/`](./modulo-13-certificacao-architect-professional/09-certificado/) · [CertPrep CCAR-P](https://certprep.pratechlabs.com/claude/ccar-p/learn/)

**O que você aprende:** preparar a certificação **CCAR-P** (arquiteto) — desenho de solução, modelos/prompt/contexto, integração, evals, governança, stakeholders e produtividade com Claude Code/Agent SDK.

| Domínio | Pasta | Principais aprendizados |
|---------|-------|-------------------------|
| D1 Solution Design & Architecture | [`01-solution-design-architecture`](./modulo-13-certificacao-architect-professional/01-solution-design-architecture/) | Delegação Claude/humano, padrões, orquestrador/subagente, superfície e runtime |
| D2 Models, Prompting & Context | [`02-models-prompting-context`](./modulo-13-certificacao-architect-professional/02-models-prompting-context/) | Tier de modelo, system prompt, CoT/thinking, cache breakpoints, lifecycle de contexto |
| D3 Integration | [`03-integration`](./modulo-13-certificacao-architect-professional/03-integration/) | Tools least privilege, RAG/hybrid/rerank, MCP × API/CLI × A2A, confiabilidade (429, idempotência) |
| D4 Evaluation, Testing & Optimization | [`04-evaluation-testing-optimization`](./modulo-13-certificacao-architect-professional/04-evaluation-testing-optimization/) | Evals, LLM-as-judge, shadow/canary, causa raiz, custo/latência, migração de modelo |
| D5 Governance, Safety & Risk | [`05-governance-safety-risk`](./modulo-13-certificacao-architect-professional/05-governance-safety-risk/) | Guardrails, prompt injection, HITL, compliance (residência, ZDR, PII), bias |
| D6 Stakeholder & Lifecycle | [`06-stakeholder-lifecycle`](./modulo-13-certificacao-architect-professional/06-stakeholder-lifecycle/) | Compromissos inviáveis, ADR, handoff, runbooks e escalonamento |
| D7 Developer Productivity & Ops | [`07-developer-productivity-ops`](./modulo-13-certificacao-architect-professional/07-developer-productivity-ops/) | Packaging, permission modes, hooks, accountability de código gerado por IA |
| Glossário D7 (adoção) | [`74-glossario-adocao.md`](./modulo-13-certificacao-architect-professional/07-developer-productivity-ops/conteudo/74-glossario-adocao.md) | Rollout, chat, stall, Skills, champions — vocabulário da prova vs CI/deploy |
| Resumo e simulados | [`08-resumo-e-simulados`](./modulo-13-certificacao-architect-professional/08-resumo-e-simulados/) | Resumo, amostras do guia e simulado |
| Certificado / guia | [`09-certificado`](./modulo-13-certificacao-architect-professional/09-certificado/) | Exam Guide e artefatos oficiais de estudo |
| Lab agent workflow | [`11-lab-agent-workflow-ecommerce`](./modulo-13-certificacao-architect-professional/11-lab-agent-workflow-ecommerce/) | Claude Code + Agent SDK: e-mail e-commerce, MCP, Skills, hooks Pre/Post, HITL |

**Competências do módulo:** decisões de arquitetura sob restrições reais; integration reliability; evals e rollout; governança; comunicação com stakeholders; enablement de times com Claude Code.

---

## Requisitos gerais

Ferramentas e tecnologias usadas ao longo do repositório (instale conforme o exemplo que for executar):

| Recurso | Uso típico |
|---------|------------|
| **Node.js 22+** (24+ recomendado para MCP) | Exemplos TypeScript/JavaScript, agentes LangGraph, frontends Angular, servidores MCP |
| **Python 3.10–3.13** | Runtime de agentes por contrato, labs CrewAI/Nexus, scripts de fine-tuning e avaliação |
| **Docker** | APIs legadas, stack local, Postgres e serviços auxiliares |
| **Minikube / Kubernetes** | Labs de GitOps e operações |
| **LocalStack** | Emulação de serviços cloud em laboratório |
| **Ollama** | LLM local (API compatível OpenAI); opcional com GPU |
| **FFmpeg** | Skills e pipelines de vídeo |
| **Cursor / VS Code** | Clientes MCP, Agent Skills, Playwright MCP, Genkit UI |
| **LangGraph Studio** | Inspecionar e depurar grafos de agentes (`langgraph:serve`) |
| **gcloud + Firebase CLI** | Deploy Capstone (Cloud Run, Hosting, WIF/Actions) |
| **Chromium (Playwright)** | Automação E2E via MCP (`npx playwright install chromium`) |
| **Arquivo `.env`** | Segredos e endpoints (copiar de `.env.example` quando existir) |

### Chaves e serviços externos (conforme o exemplo)

| Variável / serviço | Finalidade |
|--------------------|------------|
| `OPENROUTER_API_KEY` | LLMs via OpenRouter (agentes, Genkit, embeddings cloud) |
| `GROQ_API_KEY` | Llama via Groq nos labs de AI-Ops |
| `GEMINI_API_KEY` | Alternativa Genkit / Vertex conforme o fluxo |
| Credenciais **Neo4j** | Indexação vetorial e Text-to-Cypher |
| Conta **GCP / Vertex AI** | Fine-tuning via API, Capstone, Cloud SQL |
| Tokens **GitHub / Jira** | Integrações de backlog e automação de board |
| **Langfuse** | Observabilidade de traces LLM (Capstone) |

### Stack de bibliotecas e protocolos (visão geral)

- **ML / LLM:** TensorFlow.js, Transformers.js, LangChain, LangGraph, Anthropic API / Claude Code / Agent SDK, Genkit + Zod  
- **Dados / retrieval:** Neo4j, embeddings, RAG (hybrid, contextual, rerank), pgvector  
- **Integração agentic:** MCP (tools/resources/prompts), Agent Skills, adapters REST/DB/MCP  
- **Web / produto:** Angular, NestJS, Nx, Fastify, Streamlit  
- **Qualidade:** Cypress (`cy.prompt`), Playwright MCP, eval suites YAML/JSON  
- **Ops:** CrewAI, Checkov/Trivy, CI/CD, FinOps, guardrails K8s  
- **Cloud:** npm/Verdaccio (publicação MCP), Firebase Hosting, Cloud Run  

## MCP no workspace

Servidores registrados em [`.cursor/mcp.json`](./.cursor/mcp.json) (recarregue em **Settings → MCP** após subir dependências locais):

| Servidor | Função |
|----------|--------|
| `ciphersuite-mcp` | Tools de criptografia (AES) via MCP |
| `customers-mcp` | API de clientes exposta como MCP |
| `customers-secure-mcp` | MCP com autenticação, papéis e rate limit |
| `customers-mcp-public` | Pacote npm público [`@gorgan/customers-mcp`](https://www.npmjs.com/package/@gorgan/customers-mcp) |
| `nx-mcp` | Assistência ao monorepo Nx |
| `playwright-test-cfp` | Automação Playwright MCP (app em `http://localhost:4200`) |
| `angular-cli-pix-app` / `angular-cli-capstone` | MCP do Angular CLI nos apps web |
| `playwright-capstone` | Sessão Playwright isolada para o Capstone |
| `langfuse-docs` | Documentação Langfuse via MCP remoto |
| `github-cli` | Bridge local para GitHub CLI |
| `guardiao-familia-agents` | MCP do gateway de agentes Guardião Família |

Agentes LangGraph também podem subir MCP por **stdio** como processo filho (sem depender do Cursor).

## Como navegar

1. Escolha o tema na lista de módulos acima e abra o `README` correspondente.  
2. Siga o objetivo, o passo a passo e os critérios de sucesso do exemplo.  
3. Configure `.env` e as ferramentas da tabela de requisitos antes de executar.

## Autor / contexto

Material alinhado à pós **Engenharia de IA Aplicada (UNIPDS)**. Exemplos, extensões e documentação didática: **Pedro Augusto** ([`pedroaugustogti/pos-unipds-IA`](https://github.com/pedroaugustogti/pos-unipds-IA)).
