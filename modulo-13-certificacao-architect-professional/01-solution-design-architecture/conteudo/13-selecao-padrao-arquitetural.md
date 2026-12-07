# 1.3 — Seleção de padrão arquitetural

> **CCAR-P · D1 Solution Design and Architecture · 1.3**
> Fonte: Exam Guide v1.1 (7 dez 2026) · [Building effective agents](https://www.anthropic.com/engineering/building-effective-agents) · [CCAR-P Learn](https://certprep.pratechlabs.com/claude/ccar-p-v2/learn/)

## Objetivo

Escolher entre **workflow**, **agentic**, **augmented LLM** e **padrões baseados em Skills**, considerando reuso, governança e risco, e **justificar o limite de delegação** (até onde o modelo decide o fluxo). Princípio central: **o padrão mais simples que atende o requisito**. Complexidade só se paga com ganho mensurável.

## Conceitos-chave

### Os padrões

| Padrão | Quem controla o fluxo | Quando usar | Custo/risco |
|--------|----------------------|-------------|-------------|
| **Augmented LLM** (1 chamada + retrieval/tools/memória) | Código chama o modelo 1× | Pergunta-resposta, classificação, extração, RAG simples | Mais barato, mais previsível |
| **Workflow** (prompt chaining, routing, parallelization, orchestrator-workers, evaluator-optimizer) | **Código define o caminho**; LLM executa passos | Passos conhecidos, auditoria exigida, SLA firme | Previsível; menos flexível |
| **Agentic** (loop: modelo decide próximo passo/tool até terminar) | **Modelo decide o caminho** | Problema aberto, nº de passos imprevisível, exploração | Latência/custo variáveis; mais difícil de testar/limitar |
| **Skills** (pacotes de instruções + scripts + recursos carregados sob demanda) | Humano/organização empacota expertise; modelo carrega quando relevante | Procedimento **recorrente e padronizado** reutilizável entre agentes/times | Governança por versionamento; progressive disclosure poupa contexto |

### Subpadrões de workflow (do guia Anthropic)

| Subpadrão | Uso |
|-----------|-----|
| Prompt chaining | Tarefa decomponível em passos sequenciais com gates entre eles |
| Routing | Classificar entrada e enviar a prompt/modelo especializado (ex.: tier barato p/ FAQ) |
| Parallelization | Seções independentes ou votação (consenso) |
| Orchestrator-workers | Subtarefas **dinâmicas** não previsíveis (ver [1.4](./14-orquestrador-subagente.md)) |
| Evaluator-optimizer | Gerar → criticar → refinar quando há critério claro |

### Árvore de decisão

1. Uma chamada com bom contexto resolve? → **Augmented LLM**.
2. Passos conhecidos e estáveis? → **Workflow** (chaining/routing).
3. Número/ordem de passos depende do que se descobre pelo caminho? → **Agentic** (com limites: max turns, budget, allowlist de tools, gates).
4. Procedimento repetido em vários agentes/projetos, precisa de versionamento e reuso? → **Skill** (pode ser usada *dentro* de workflow ou agentic).

### Limite de delegação

Quanto mais autonomia, mais **controles compensatórios**: limites de iteração, orçamento de tokens, tools mínimas, gates em ações irreversíveis, trace completo. Se a tarefa é **regulada/auditada**, prefira workflow com passos nomeados — o auditor consegue apontar *qual passo* decidiu *o quê*.

### Skills vs. alternativas

| Necessidade | Skill | Prompt no system | Subagente | Tool/MCP |
|-------------|:----:|:----:|:----:|:----:|
| Playbook procedural reutilizável, carregado sob demanda | ✅ | ❌ (infla contexto sempre) | — | — |
| Acesso a sistema externo/dados vivos | — | — | — | ✅ |
| Isolar contexto de pesquisa pesada | — | — | ✅ | — |
| Regra que vale **sempre** em toda chamada | — | ✅ | — | — |

## Armadilhas de prova

| Armadilha | Correção |
|-----------|----------|
| "Agente autônomo é sempre superior" | Só se o fluxo for imprevisível; senão workflow é mais barato e testável |
| Usar agentic para processo regulado com passos fixos | Workflow com gates |
| Colocar playbook de 8k tokens no system prompt de todos os agentes | Skill com progressive disclosure |
| Skill como substituto de controle de acesso | Skill é instrução/código empacotado, não permissão |
| Multi-agente "porque é moderno" sem requisito de paralelismo/isolamento | Tokens multiplicados; justificar com benefício |
| Esquecer de limitar o loop agentic | max turns, budget, stop conditions |

## Exemplo corporativo

**Operações de RH — onboarding.**

- Triar solicitação ("preciso de acesso X") → **routing** barato (classificar tipo).
- Gerar checklist de documentos → **augmented LLM** (RAG na política).
- Investigar incidente de acesso desconhecido → **agentic** com tools read-only, max 15 turnos.
- Procedimento "relatório mensal de headcount" usado por 4 times → **Skill** versionada (`headcount-report/SKILL.md` + script).

## Snippet de código

Roteador de padrão por requisitos (Python):

```python
from enum import Enum

class Pattern(str, Enum):
    AUGMENTED = "augmented_llm"
    WORKFLOW = "workflow"
    AGENTIC = "agentic"
    SKILL = "skill"

def choose(req: dict) -> list[Pattern]:
    out: list[Pattern] = []
    if req["steps_known"] and req["audited"]:
        out.append(Pattern.WORKFLOW)
    elif req["single_call_sufficient"]:
        out.append(Pattern.AUGMENTED)
    elif req["open_ended"]:
        out.append(Pattern.AGENTIC)   # exige max_turns, budget, allowlist
    else:
        out.append(Pattern.WORKFLOW)
    if req["reused_across_teams"]:
        out.append(Pattern.SKILL)
    return out
```

Skill empacotada (`SKILL.md`):

```markdown
---
name: headcount-report
description: Gera relatório mensal de headcount. Use quando pedirem headcount, turnover ou quadro de pessoal.
---
# Headcount report
1. Execute `scripts/extract.py --month $MONTH` (retorna CSV).
2. Valide totais com `scripts/check.py` (números NÃO são calculados pelo modelo).
3. Redija sumário executivo seguindo `templates/exec.md`.
```

Limites de um agente (TypeScript):

```ts
const AGENT_LIMITS = {
  maxTurns: 15,
  maxInputTokens: 400_000,
  allowedTools: ["search_hr_policy", "read_ticket"], // sem escrita
  requireApprovalFor: ["write_*"],
};
```

## Checklist

- [ ] Comecei pelo padrão mais simples e justifiquei cada escalada
- [ ] Sei distinguir workflow (código decide) de agentic (modelo decide)
- [ ] Defini limites e controles para qualquer loop agentic
- [ ] Usei Skill para conhecimento procedural reutilizável, não para permissões
- [ ] Citei reuso, governança e risco na justificativa

## Ver também

- [1.2](./12-avaliacao-arquitetura-e2e.md) · [ESTUDO.md](./ESTUDO.md) · [1.4](./14-orquestrador-subagente.md)
- Skills em Claude Code (modulo-12): [`32-skills-e-commands.md`](../../../modulo-12-certificacao-architect-foundations/2-claude-code-configuration-workflows/conteudo/32-skills-e-commands.md)
- Packaging (D2): [2.5](../../02-models-prompting-context/conteudo/25-cache-breakpoints.md)
- [Agent Skills — docs](https://docs.anthropic.com/en/docs/agents-and-tools/agent-skills/overview)
