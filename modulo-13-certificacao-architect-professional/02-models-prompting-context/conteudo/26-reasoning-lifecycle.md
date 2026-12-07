# 2.6 — Reasoning effort e ciclo de vida de contexto

> **CCAR-P · D2 Models/Prompting/Context · 2.6**
> Fonte: Exam Guide v1.1 (7 dez 2026) · [Extended thinking](https://docs.anthropic.com/en/docs/build-with-claude/extended-thinking) · [Context editing](https://docs.anthropic.com/en/docs/build-with-claude/context-editing) · [Memory tool](https://docs.anthropic.com/en/docs/agents-and-tools/tool-use/memory-tool)

## Objetivo

Alocar **esforço de reasoning** e escolher a estratégia — **context editing**, **memory tool** ou **compaction** — para **agentes de longa duração** com requisitos de latência e acurácia. Em agentes longos o contexto vira o recurso escasso: gerenciar seu ciclo de vida é parte da arquitetura.

## Conceitos-chave

### Reasoning effort

| Alavanca | Efeito | Quando aumentar | Quando reduzir |
|----------|--------|-----------------|----------------|
| `thinking.budget_tokens` (extended thinking) | Mais espaço de raciocínio antes de responder | Planejamento, matemática, código difícil, ambiguidade | Extração, roteamento, FAQ |
| Parâmetro de effort / adaptive thinking (modelos mais novos; verificar suporte) | Modelo ajusta profundidade | Passos críticos de agente | Passos mecânicos |
| Tier do modelo | Capacidade bruta | Quando effort alto não basta | Latência/custo |
| Prompt/decomposição | Reduz necessidade de thinking | Tarefa mal especificada | — |

Trade-off: mais reasoning ⇒ **mais latência e custo (tokens de saída)**; ganho de acurácia **decresce** após certo ponto. Alocar por **etapa**: effort alto no planejamento/decisão; baixo em passos mecânicos.

Em loops com tools, preservar os blocos `thinking` (com assinatura) nas chamadas seguintes quando exigido pelo modelo.

### Ciclo de vida do contexto em agentes longos

O histórico cresce com mensagens e **resultados de tools**. Opções:

| Estratégia | O que faz | Melhor para | Risco |
|-----------|-----------|-------------|-------|
| **Context editing** | Remove automaticamente conteúdo antigo/volumoso (ex.: resultados de tools antigos, blocos de thinking) mantendo o resto | Muitas chamadas de tool com saídas grandes e descartáveis | Perder dado que seria necessário depois |
| **Memory tool** | Agente grava/lê **arquivos de memória persistentes fora da janela** | Fatos/decisões a preservar entre limpezas e **entre sessões**; progresso de tarefa | Disciplina de escrita; memória desatualizada/inconsistente; segurança do conteúdo gravado |
| **Compaction** | Resume o histórico em um resumo e continua com contexto novo | Conversas/tarefas longas que se aproximam do limite, onde narrativa importa | Perda de detalhes no resumo; custo/latência do resumo |

Combinação típica: **context editing** limpa o volume bruto; **memory** guarda os fatos duráveis; **compaction** cobre o resto quando a janela aperta.

### Matriz de escolha

| Situação | Estratégia |
|----------|-----------|
| 200 chamadas de busca com resultados longos, só últimos 5 importam | Context editing (limpar tool results antigos) |
| Agente precisa lembrar preferências/decisões em dias diferentes | Memory tool |
| Sessão de debugging com raciocínio contínuo próximo ao limite | Compaction (resumo preservando decisões, arquivos tocados, pendências) |
| Fatos críticos (IDs, valores aprovados) | **Memória estruturada/externa**, nunca confiar só em resumo |
| Latência apertada | Evitar compaction frequente; editing é mais barato |
| Acurácia crítica em detalhes antigos | Memory/retrieval; não resumir agressivamente |

### Boas práticas

- Persistir **estado essencial** (plano, IDs, decisões) fora da janela antes de limpar/compactar.
- Definir **gatilhos** (ex.: > 70% da janela) e **o que manter** (últimos N tool uses, fatos fixos).
- Reconciliar caching: editar/compactar **invalida prefixo** a partir do ponto alterado — planejar breakpoints ([2.5](./25-cache-breakpoints.md)).
- Tratar conteúdo de memória como **não confiável** (risco de injection persistente).
- Medir regressão de acurácia após compaction com evals.

## Armadilhas de prova

| Armadilha | Correção |
|-----------|----------|
| Aumentar contexto/thinking ao máximo sempre | Latência/custo; alocar por etapa |
| Compaction para tudo | Perde detalhes; fatos críticos vão para memória estruturada |
| Memory tool como substituto de retrieval do corpus | Memória guarda estado do agente, não base de conhecimento |
| Context editing que remove o dado ainda necessário | Definir regras de retenção; persistir antes |
| Ignorar impacto no cache | Edição muda prefixo |
| Thinking alto em passos mecânicos | Desperdício |
| Memória sem política de escrita/validação | Lixo acumulado, injection persistente |
| Confiar em resumo para valores monetários/IDs | Guardar literalmente em estado externo |

## Exemplo corporativo

**Agente de migração de código legado (COBOL → Java), sessões de horas.** Problemas: histórico enche de diffs e logs de teste; agente "esquece" decisões de design.

- **Effort**: alto na análise de módulo e decisões de arquitetura; baixo em refactors mecânicos.
- **Context editing**: limpar resultados de `run_tests`/`read_file` com mais de 10 tool calls.
- **Memory**: `/memories/decisions.md` (padrões adotados), `/memories/progress.md` (módulos concluídos/pendentes).
- **Compaction**: acionada a 75% da janela, preservando: objetivo, decisões, arquivos modificados, próximos passos.

Detalhe em [`../exemplos/caso-03-contexto-agente-longo.md`](../exemplos/caso-03-contexto-agente-longo.md).

## Snippet de código

Context editing + thinking (Python; nomes beta podem mudar — confirmar docs):

```python
resp = client.beta.messages.create(
    model="claude-sonnet-4-5",
    max_tokens=6000,
    betas=["context-management-2025-06-27"],
    thinking={"type": "enabled", "budget_tokens": 3000},
    context_management={
        "edits": [{
            "type": "clear_tool_uses_20250919",
            "trigger": {"type": "input_tokens", "value": 100000},
            "keep": {"type": "tool_uses", "value": 5},
            "exclude_tools": ["memory"],
        }]
    },
    tools=TOOLS,
    messages=messages,
)
```

Política de ciclo de vida (TypeScript):

```ts
interface LifecyclePolicy {
  effort: { planning: "high"; mechanical: "low" };
  editAt: number;        // tokens → limpar tool results antigos
  compactAt: number;     // tokens → resumir
  durableFacts: string[]; // sempre em memória externa
}
export const policy: LifecyclePolicy = {
  effort: { planning: "high", mechanical: "low" },
  editAt: 100_000,
  compactAt: 150_000,
  durableFacts: ["approved_amounts", "customer_ids", "design_decisions"],
};

async function beforeTurn(state: AgentState) {
  if (state.tokens > policy.compactAt) {
    await persistFacts(state, policy.durableFacts);   // antes de resumir
    state.messages = await compact(state.messages);
  }
}
```

Memória (YAML/Markdown):

```yaml
# /memories/progress.md
objetivo: migrar módulo PAGAMENTOS para Java 21
concluidos: [CALCJURO, VALIDACPF]
pendentes: [BATCHREM]
decisoes:
  - "usar BigDecimal com RoundingMode.HALF_EVEN"
  - "sem Spring no core"
```

## Checklist

- [ ] Alocação de effort por etapa (alto no planejamento, baixo no mecânico)
- [ ] Escolhi editing vs memory vs compaction pelo tipo de informação e risco de perda
- [ ] Fatos críticos persistidos fora da janela e fora de resumos
- [ ] Gatilhos e regras de retenção definidos
- [ ] Considerei invalidação de cache
- [ ] Memória tratada como não confiável; política de escrita
- [ ] Medi acurácia/latência após a estratégia

## Ver também

- [2.5](./25-cache-breakpoints.md) · [ESTUDO.md](./ESTUDO.md)
- Exemplo: [`../exemplos/caso-03-contexto-agente-longo.md`](../exemplos/caso-03-contexto-agente-longo.md)
- Sessões e contexto em Claude Code (modulo-12): [`../../../modulo-12-certificacao-architect-foundations/2-claude-code-configuration-workflows/conteudo/36b-cenarios-cicd-sessions-findings.md`](../../../modulo-12-certificacao-architect-foundations/2-claude-code-configuration-workflows/conteudo/36b-cenarios-cicd-sessions-findings.md)
- Confiabilidade (D3): [`../../03-integration/conteudo/38-confiabilidade-producao.md`](../../03-integration/conteudo/38-confiabilidade-producao.md)
