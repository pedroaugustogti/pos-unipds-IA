# Descoberta progressiva: skill em camadas + tool search

> Skill **3.7** · Fontes: [Agent Skills — overview](https://docs.anthropic.com/en/docs/agents-and-tools/agent-skills/overview) · [Equipping agents with Agent Skills](https://www.anthropic.com/engineering/equipping-agents-for-the-real-world-with-agent-skills) · [Code execution with MCP](https://www.anthropic.com/engineering/code-execution-with-mcp)

## Cenário corporativo

Consultoria com playbooks de proposta por setor (banco, varejo, saúde), cada um com ~15k tokens + planilhas de preço. Antes: todos no system prompt (45k tokens/chamada). Depois: skills com 3 níveis; só o setor relevante é carregado.

## Estrutura

```
.claude/skills/proposta-setor-banco/
├── SKILL.md                 # nível 1 (frontmatter) + nível 2 (corpo, enxuto)
├── reference/
│   ├── regulacao-bacen.md   # nível 3 — lido só se necessário
│   └── casos-referencia.md
├── templates/proposta.docx
└── scripts/calcular_preco.py  # nível 3 — EXECUTADO, não carregado no contexto
```

## SKILL.md

```markdown
---
name: proposta-setor-banco
description: Monta propostas comerciais para clientes do setor bancário (regulação BACEN/CMN, casos de referência, precificação). Use quando o pedido citar banco, fintech, IF, crédito ou compliance financeiro.
---

# Proposta — Setor Bancário

## Fluxo
1. Identifique escopo e porte do cliente (pergunte se faltar).
2. Para requisitos regulatórios, leia [reference/regulacao-bacen.md](reference/regulacao-bacen.md) **somente se** o escopo envolver dados/pagamentos.
3. Calcule preço com `python scripts/calcular_preco.py --horas H --senioridade S` (não recalcule manualmente).
4. Preencha `templates/proposta.docx`.

## Regras
- Nunca prometa prazo sem checar `get_team_capacity` (tool).
- Casos de referência: [reference/casos-referencia.md](reference/casos-referencia.md) (consulte por setor/tema).
```

## Níveis e custo

| Nível | Conteúdo | Quando carrega | Tokens |
|-------|----------|----------------|--------|
| 1 | `name` + `description` (3 setores) | Sempre | ~300 total |
| 2 | Corpo do `SKILL.md` do setor ativado | Ao acionar | ~1,5k |
| 3 | `reference/*.md` | Se o agente decide ler | 0–12k |
| 3 | `scripts/*.py` | Executado (só stdout entra) | ~0,2k |

Antes: ~45k fixos. Depois: ~0,3k + ~1,5k + (0–12k) por tarefa.

## Descrições que roteiam (bom × ruim)

| Ruim | Bom |
|------|-----|
| "Ajuda com propostas" | "Monta propostas para o **setor bancário** (BACEN/CMN, crédito). Use quando citar banco, fintech, IF." |
| "Documentos" | "Gera relatório de conciliação **a partir de CSV de extrato**. Use ao receber extrato bancário." |

Descrições sobrepostas entre skills → ativação errada.

## Tool search / MCP em camadas (código)

```ts
// Núcleo sempre carregado; resto deferred (descoberto sob demanda)
const tools = [
  ...coreTools,                                    // ~8 tools críticas
  { type: "tool_search_tool_regex_20251119", name: "tool_search_tool_regex" },
  ...mcpTools.map(t => ({ ...t, defer_loading: true })),   // não entram no contexto até serem buscadas
];
```

> Nomes/versões do tool search podem mudar — confirme na [documentação atual](https://docs.anthropic.com/en/docs/agents-and-tools/tool-use/tool-search-tool).

## Code execution com MCP (menos tokens)

```ts
// Agente escreve código; só o resumo volta ao contexto
import { getSheet } from "./servers/google-drive";
import { updateLead } from "./servers/salesforce";

const rows = await getSheet({ id: "precos-2026" });        // 10.000 linhas ficam fora do contexto
const resumo = rows.filter(r => r.setor === "banco").slice(0, 5);
console.log(resumo);                                         // apenas isto entra
```

## Quando NÃO usar progressivo

- Instruções pequenas, sempre usadas → system prompt + prompt caching.
- SLA de latência rígido que não tolera turn extra → pré-carregar o núcleo.

## Armadilhas

- Descrição genérica → skill nunca ativa.
- SKILL.md gigante (perde o benefício do nível 3).
- Referências aninhadas em profundidade.
- Colocar o script no contexto em vez de executá-lo.

## Ver também

- [3.7](../conteudo/37-descoberta-progressiva.md) · [3.1](../conteudo/31-least-privilege-tools.md)
