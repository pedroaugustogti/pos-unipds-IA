# ADR-005: Orquestração com subagents opcional

## Status

Aceito (Epic G) — default monolítico.

## Contexto

CCAR D1 no lab 11 usa `.claude/agents` e coordenação no Claude Code. Produção inbox usa **router** ou **lead** monolítico; não exige spawn de subagents.

## Decisão

- Fluxo default: `MonolithicCaseFlow` + `prompts/lead.md`.
- Fluxo CCAR: `--orchestrated` ou `ACME_ORCHESTRATED_CASE=true` → `CaseOrchestrator` (lookup + payment em paralelo, depois `lead-orchestrated.md`).
- Subagents limitados por `SubagentDefinition` e YAML; sem `process_refund`.

## Alternativas rejeitadas

- Orquestração obrigatória — custo 3× LLM no inbox sem ganho operacional.
- Reimplementar Agent SDK spawn — fora de escopo (IMPLEMENTATION-PLAN §1.2).

## Consequências

- Estudo/certificação: paridade conceitual com lab 11 agents.
- Harness de acerto continua usando lead monolítico salvo teste explícito orchestrated.

## Referências

- `CaseOrchestrator`, `SubagentRunner`
- `docs/DEBUGGING.md` § modos de execução