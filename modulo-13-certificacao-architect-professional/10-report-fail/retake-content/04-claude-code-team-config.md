# P0.04 — Config Claude Code / ambientes de time (**0%**)

> Skills **7.1 / 7.2** · [`71-packaging-workflows.md`](../../07-developer-productivity-ops/conteudo/71-packaging-workflows.md) · [`72-agent-sdk-config.md`](../../07-developer-productivity-ops/conteudo/72-agent-sdk-config.md) · ESTUDO D7: [`../07-developer-productivity-ops/conteudo/ESTUDO.md`](../../07-developer-productivity-ops/conteudo/ESTUDO.md)

## Por que zerou

Itens de **config enforceável**: managed settings, plugins/marketplace, permission modes, hooks. Confundir `CLAUDE.md` (guidance) com controle determinístico zera.

## Cola de decisão

| Necessidade | Mecanismo |
|-------------|-----------|
| Regra que **ninguém burla** (org-wide) | **Managed settings** (+ hook se preciso) |
| Padronizar workflow em N times | **Plugin + marketplace** versionado |
| “Não rode X” de verdade | Hook `PreToolUse` / `permissions.deny` — não só texto no CLAUDE.md |
| CI sem humano | `dontAsk` + allowlist + `--max-turns` + runner isolado |
| Explorar repo sem mudar | `plan` |
| Editar rápido, bash ainda gated | `acceptEdits` |
| Sandbox total / lab | `bypassPermissions` **só** em sandbox; managed pode desabilitar |

## Permission modes (memorizar)

| Modo | Pergunta? | Edita? | Bash |
|------|-----------|--------|------|
| default | sim | após aprovar | após aprovar |
| acceptEdits | só bash/outros | auto | regras |
| plan | — | não | não |
| dontAsk | nunca | só allow | só allow |
| bypassPermissions | nunca | tudo | tudo |

## Armadilhas

- CLAUDE.md como “enforcement”
- `bypassPermissions` em máquina de dev corporativa
- Plugin sem versionamento / marketplace

## Autoteste

1. Managed vs project settings: quem vence?
2. Como forçar deny de `Bash(curl *)`?
3. CI headless: qual mode + quais caps?

## Ligação

3.1 least privilege · 5.4 HITL · 7.3 accountability · exemplos em `07-developer-productivity-ops/exemplos/`
