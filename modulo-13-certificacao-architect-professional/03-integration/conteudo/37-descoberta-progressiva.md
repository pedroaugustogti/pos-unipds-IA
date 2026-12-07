# 3.7 — Descoberta progressiva × carga monolítica de contexto

> **CCAR-P · D3 Integration (21%) · Skill 3.7**
> Fontes: Exam Guide v1.1 · [Anthropic — Agent Skills (overview)](https://docs.anthropic.com/en/docs/agents-and-tools/agent-skills/overview) · [Engineering — Equipping agents with Agent Skills](https://www.anthropic.com/engineering/equipping-agents-for-the-real-world-with-agent-skills) · [Code execution with MCP](https://www.anthropic.com/engineering/code-execution-with-mcp) · [Effective context engineering for agents](https://www.anthropic.com/engineering/effective-context-engineering-for-ai-agents) · [Tool search tool](https://docs.anthropic.com/en/docs/agents-and-tools/tool-use/tool-search-tool) · [Claude Code — Memory (CLAUDE.md)](https://docs.anthropic.com/en/docs/claude-code/memory) · [MCP — Resources](https://modelcontextprotocol.io/specification/2025-06-18/server/resources)

## Objetivo

Comparar **progressive discovery** (carregar sob demanda, em camadas) com **carga monolítica** (tudo de uma vez) segundo **demanda de contexto** e **tolerância a latência**, e escolher/desenhar a abordagem adequada.

## Conceitos

### Ideia central

> Contexto é recurso finito. Carregue **metadados primeiro, detalhes só quando o agente decidir que precisa**.

### Níveis (padrão Agent Skills)

| Nível | Conteúdo | Quando entra no contexto | Custo típico |
|-------|----------|--------------------------|--------------|
| **1 — Metadata** | `name` + `description` (frontmatter) | Sempre (startup) | ~100 tokens/skill |
| **2 — Instruções** | Corpo do `SKILL.md` | Quando a skill é acionada | < ~5k tokens |
| **3 — Recursos** | Arquivos referenciados, scripts, templates | Só se o agente abrir/executar | Praticamente ilimitado (scripts executam **sem** carregar código no contexto) |

O mesmo padrão aparece em: **tool search** (descobrir tools sob demanda), **MCP resources** (listar → ler), **code execution com MCP** (filesystem de APIs: `ls servers/` → importar só o necessário), **CLAUDE.md hierárquico** (carrega por diretório), **RAG/agentic search** (`list` → `open`).

### Carga monolítica × progressiva

| Critério | Monolítica | Progressiva |
|----------|-----------|-------------|
| **Contexto inicial** | Alto (tudo upfront) | Baixo (índice/metadata) |
| **Latência da 1ª resposta** | Maior TTFT (prefixo grande) — mitigável com cache | Menor TTFT; **+1..N turns** para descobrir |
| **Latência total** | Menor se **tudo é sempre necessário** | Maior se precisa de muitos hops |
| **Acurácia com muito material** | Tende a cair (ruído, "context rot", seleção ambígua de tools) | Maior foco; risco de **não descobrir** o recurso certo |
| **Custo de tokens** | Paga tudo em toda chamada (cache amortiza) | Paga só o usado |
| **Previsibilidade** | Alta | Menor (trajetória varia) |
| **Dependência de boas descrições** | Baixa | **Alta** (descrição é o roteador) |

### Quando usar cada um

| Cenário | Escolha |
|---------|---------|
| Instruções pequenas (< ~poucos k tokens), **sempre** relevantes, estáveis | Monolítico (+ **prompt caching**) |
| Dezenas/centenas de tools (vários servidores MCP) | **Progressivo** (tool search / code execution) |
| Biblioteca grande de procedimentos/documentos usados esporadicamente | **Progressivo** (Skills / resources) |
| SLA de latência muito rígido e conteúdo pequeno, sempre usado | Monolítico + cache |
| Agentes longos (muitas voltas) onde tool results se acumulam | Progressivo + limpeza de contexto (context editing/compaction) |
| Tarefa que **sempre** precisa dos mesmos 3 documentos | Monolítico: evita hops inúteis |

Híbrido típico: **núcleo pequeno sempre carregado** (regras, persona, tools críticas) + **periferia sob demanda**.

### Como projetar para descoberta funcionar

1. **Descrições discriminativas**: *o que faz* + *quando usar* (gatilhos), sem sobreposição entre skills/tools.
2. **Nomes consistentes e namespaced** (`crm_search`, `crm_get_account`).
3. **Índice navegável**: README/manifest que liste e aponte (um nível de profundidade; evitar referências aninhadas profundas).
4. **Arquivos pequenos e focados** (o agente lê só o necessário); arquivos longos com sumário.
5. **Scripts para trabalho determinístico** (executar ≠ ler; economiza tokens).
6. **Tool search**: marcar tools raras como *deferred*; manter 3–5 mais usadas carregadas.
7. **Medir**: taxa de descoberta correta, nº de turns extras, tokens economizados.

### Anti-padrões de monólito

- System prompt gigante com todos os procedimentos "por garantia".
- 15 servidores MCP × 20 tools carregados em todo request.
- Colar o runbook completo quando 1 seção é relevante.
- Tool results enormes persistindo no histórico.

## Armadilhas

| Armadilha | Por quê erra |
|-----------|--------------|
| Progressivo com descrições vagas | Agente nunca ativa o recurso certo |
| Monólito "porque é mais simples" em 200 tools | Contexto inflado + seleção pior |
| Progressivo para conteúdo pequeno sempre usado | Hops extras sem ganho |
| Ignorar latência dos turns de descoberta | Ruim em SLA apertado → pré-carregar o núcleo |
| Referências aninhadas profundas | Leitura parcial, perda de informação |
| Esquecer que **cache** viabiliza monólitos estáveis | Pode ser a melhor opção para prefixo fixo |
| Esperar que prompt "use a skill X" garanta ativação | Depende da descrição/trigger; testar |
| Carregar tool de baixo uso "para garantir" | Contraria least-privilege/contexto (3.1) |

## Exemplo corporativo

**Consultoria — agente de proposta com 12 servidores MCP (≈ 240 tools, ~55k tokens só em definições):**

- *Antes:* tudo carregado; seleção errada de tools similares; TTFT alto; custo alto.
- *Depois:*
  - Núcleo (8 tools: busca de CRM, templates, calendário) sempre carregado.
  - Demais tools *deferred* via tool search.
  - Playbooks setoriais (banco, varejo, saúde) como **Skills**: metadata 100 tokens cada; corpo sob demanda.
  - Dados volumosos (planilhas de preço) processados via **code execution** — apenas o resumo volta ao contexto.
- *Resultado esperado:* contexto inicial −80%; seleção de tool mais precisa; +0–2 turns nos casos de cauda longa (aceitável: tarefa assíncrona).

Estrutura de skill de exemplo: [`exemplos/progressive-discovery-skill.md`](../exemplos/progressive-discovery-skill.md).

## Checklist

- [ ] Explico os 3 níveis (metadata → instruções → recursos)
- [ ] Comparo contexto/latência/acurácia/custo de monolítico × progressivo
- [ ] Sei quando monolítico + cache vence
- [ ] Escrevo descrição que roteia (o quê + quando)
- [ ] Proponho híbrido (núcleo + periferia)

## Ver também

- [3.1 Least-privilege](./31-least-privilege-tools.md) · [3.5 Retrieval](./35-arquitetura-retrieval.md) · [3.6 Mecanismo de conexão](./36-mecanismo-conexao.md)
- Context lifecycle (D2): [02-models-prompting-context](../../02-models-prompting-context/)
- [ESTUDO.md](./ESTUDO.md)
- Exemplo: [progressive-discovery-skill.md](../exemplos/progressive-discovery-skill.md)
- Guia PT: [Exam Guide](../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
