# D7 — Developer Productivity and Operational Enablement (8%)

> 3 skills · [mapa](../../README.md#mapa-dos-objetivos-blueprint) · v1.1 (7 dez 2026): peso **7% → 8%** (≈ 5 de 60 itens pontuados)

## Objetivo

Empacotar, configurar e governar Claude Code / Agent SDK para times e CI com **guardrails determinísticos**, mantendo **ownership humano** do código gerado por IA.

## Peso e estratégia

| Item | Valor |
|------|-------|
| Peso v1.1 | **8%** (era 7%) → ~5 itens |
| Esforço | Dias 16–17; prático: se você usa Claude Code no dia a dia, revisar só os termos exatos (modes, managed, hooks) |
| Natureza | Itens de **configuração e processo**: "qual config/controle?" |
| Ponte | D3.1 least privilege · D5.2/5.3 injeção e supply-chain · D5.4 HITL |

## Trilha

| Skill | Arquivo | One-liner | Decide |
|-------|---------|-----------|--------|
| 7.1 | [71-packaging-workflows.md](./71-packaging-workflows.md) | Plugins, marketplace, managed settings | O que é **central** × por time; seguro sem supervisão |
| 7.2 | [72-agent-sdk-config.md](./72-agent-sdk-config.md) | Modes, hooks, subagents, headless | Qual **permission mode** e quais guardrails |
| 7.3 | [73-accountability-codigo-ia.md](./73-accountability-codigo-ia.md) | Ownership humano | Qual **controle de review** preserva responsabilidade |

## Glossário (adoção × CI)

Termos que confundem (*rollout, chat, stall, ship, Skills, champions*): [`GLOSSARIO-D7-ADOCAO.md`](./GLOSSARIO-D7-ADOCAO.md).

## Cola rápida

| Se o item diz… | Pense… |
|----------------|--------|
| Padronizar workflow em 40 times | **Plugin + marketplace** versionado |
| Regra que ninguém pode burlar | **Managed settings** (+ hook obrigatório) |
| Guardrail "no prompt/CLAUDE.md" | Guidance — precisa de **hook/permission deny** |
| CI sem humano | `dontAsk` + allowlist + `--max-turns` + runner isolado |
| `bypassPermissions` | Só sandbox; desabilitar via managed |
| Investigar repo/risco antes de mudar | `plan` |
| Revisar edições mas liberar edits | `acceptEdits` (bash segue regras) |
| IA gerou PR e foi mergeado | Aprovação **humana** obrigatória + CODEOWNERS + branch protection |
| "Outra IA revisa" | Apoio; não substitui accountability humana |

## Permission modes (resumo visual)

| Modo | Pergunta? | Edita? | Bash livre? | Uso |
|------|-----------|--------|-------------|-----|
| default | sim | após aprovar | após aprovar | interativo |
| acceptEdits | só p/ bash/outros | auto | regras | dev ágil/CI com allowlist |
| plan | — | **não** | **não** | planejar/ler |
| auto | classificador | política | política | longas c/ monitoração |
| dontAsk | **nunca** | só allow | só allow | CI falha-fechada |
| bypassPermissions | nunca | tudo | tudo | **sandbox** apenas |

## Exemplos / artefatos corporativos

Em [`../exemplos/`](../exemplos/): plugin completo, managed settings, settings de projeto, hook `PreToolUse`, workflow CI, script Agent SDK, checklist de accountability, CODEOWNERS, PR template, branch protection.

## Checklist final do domínio

- [ ] Decidir o que é central vs por time (tabela de 10 itens)
- [ ] Escolher permission mode sob guardrail para 4 cenários
- [ ] Escrever hook de bloqueio e deny rules
- [ ] Montar controles de review para código AI-assisted (T0–T3)
- [ ] Explicar por que `CLAUDE.md` não é enforcement

## Fontes

Exam Guide v1.1 · docs Claude Code (settings, permissions, hooks, plugins, headless) · Agent SDK · szymonpaluch, DEV.to (mudanças 7 dez), certprep/velza/certdrill
