# Caso 03 — Ciclo de vida de contexto em agente de longa duração

> CCAR-P · D2 · Skill 2.6 · [conteúdo](../conteudo/26-reasoning-lifecycle.md)

## Contexto

Banco migra módulos COBOL para Java com um agente que trabalha por horas por módulo (leitura de fontes, geração, testes). Sintomas: janela enche de logs de teste e arquivos lidos; o agente repete decisões já descartadas; latência cresce.

## Diagnóstico → estratégia

| Sintoma | Causa | Estratégia |
|---------|-------|-----------|
| Janela cheia de saídas de `run_tests`/`read_file` antigas | Tool results volumosos e descartáveis | **Context editing** (manter últimos 5 tool uses) |
| Esquece padrão de arredondamento decidido | Decisão se perdeu | **Memory tool** (`decisions.md`) |
| Sessão chega a 75% da janela com raciocínio contínuo | Histórico narrativo | **Compaction** com resumo estruturado |
| Valores/IDs trocados após resumo | Resumo é lossy | Estado crítico em **memória estruturada**, não no resumo |
| Latência alta em refactors triviais | Thinking alto em tudo | **Effort por etapa** |

## Política por etapa

| Etapa | Effort | Modelo |
|-------|--------|--------|
| Analisar módulo e propor design | Alto (thinking 6k) | Opus |
| Gerar código a partir do design | Médio | Sonnet |
| Refactors mecânicos / renomeações | Baixo/off | Sonnet/Haiku |
| Diagnosticar teste falhando | Alto sob demanda | Sonnet com thinking |

## Código

```python
resp = client.beta.messages.create(
    model="claude-sonnet-4-5",
    max_tokens=8000,
    betas=["context-management-2025-06-27"],        # confirmar beta atual nas docs
    thinking=thinking_for(step),                    # {"type":"enabled","budget_tokens":N} ou omitido
    context_management={"edits": [{
        "type": "clear_tool_uses_20250919",
        "trigger": {"type": "input_tokens", "value": 100_000},
        "keep": {"type": "tool_uses", "value": 5},
        "exclude_tools": ["memory"],
    }]},
    tools=[MEMORY_TOOL, *CODE_TOOLS],
    messages=messages,
)

def thinking_for(step: str):
    return {"planning": {"type": "enabled", "budget_tokens": 6000},
            "debug":    {"type": "enabled", "budget_tokens": 3000}}.get(step)   # mecânico → sem thinking
```

```ts
// compaction com persistência prévia de fatos críticos
async function maybeCompact(state: AgentState) {
  if (state.inputTokens < 0.75 * WINDOW) return;
  await memory.write("/memories/progress.md", renderProgress(state));   // fatos literais
  const summary = await summarize(state.messages, {
    keep: ["objetivo", "decisões", "arquivos modificados", "próximos passos"],
  });
  state.messages = [{ role: "user", content: `<resumo>${summary}</resumo>` }];
}
```

```yaml
# /memories/decisions.md
- BigDecimal + RoundingMode.HALF_EVEN para todo cálculo monetário
- Datas via java.time; proibido java.util.Date
- Sem dependência de Spring no módulo core
# /memories/progress.md
concluidos: [CALCJURO, VALIDACPF]
em_andamento: BATCHREM (testes 12/20)
pendentes: [RELAT01]
```

## Riscos e controles

| Risco | Controle |
|-------|----------|
| Editing remove dado necessário | Regras de retenção; persistir em memória antes |
| Memória com conteúdo injetado (ex.: comentário em fonte legado) | Tratar memória como não confiável; validar escrita |
| Edição/compaction invalida cache | Reposicionar breakpoints; aceitar miss pontual |
| Regressão pós-compaction | Eval de tarefas longas comparando com/sem compaction |

## Lições para a prova

- **Editing** = limpar volume descartável; **memory** = fatos duráveis/entre sessões; **compaction** = continuar narrativa quando a janela aperta.
- Fatos críticos (valores, IDs, decisões) nunca dependem só de resumo.
- Effort é alocado por etapa; máximo em tudo = latência e custo sem ganho.
