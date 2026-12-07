# 7.1 — Packaging e distribuição de workflows Claude Code

> **CCAR-P · D7 Dev Productivity (8%) · Skill 7.1** — *Packaging and Distributing Claude Code Workflows*
> Fonte: Exam Guide v1.1 (7 dez 2026) + docs Claude Code (plugins, marketplaces, settings, managed settings)
> Nota: nomes de chaves/paths abaixo seguem a doc na data de escrita; **confirme na doc atual** antes de usar em produção.

## Objetivo

Avaliar uma proposta de **packaging/distribuição** (skills, hooks, subagents, slash commands, MCP servers, plugins, marketplace, managed settings) e decidir **o que é central (governado pela plataforma) e o que é por time**, de modo que os workflows **rodem com segurança e sem supervisão** (CI, headless, devs distribuídos).

## Conceitos-chave

### Os blocos de construção

| Artefato | Onde vive | O que é | Quando usar |
|----------|-----------|---------|-------------|
| `CLAUDE.md` | Repo / `~/.claude/` / managed | Contexto e convenções persistentes | Normas do projeto, comandos de build |
| **Skill** | `.claude/skills/<n>/SKILL.md` | Capacidade carregada sob demanda (progressive disclosure) | Procedimento reutilizável com scripts/recursos |
| **Slash command** | `.claude/commands/*.md` | Prompt parametrizado invocado por `/cmd` | Atalhos de workflow |
| **Subagent** | `.claude/agents/*.md` | Agente com prompt, tools e modelo próprios (contexto isolado) | Revisão, exploração, tarefas paralelas |
| **Hook** | `settings.json` → `hooks` | Código determinístico em eventos (`PreToolUse`, `PostToolUse`, `UserPromptSubmit`, `Stop`…) | **Enforcement** (bloquear, formatar, auditar) |
| **MCP server** | `.mcp.json` / settings | Conexão a sistemas externos | Dados/ações de terceiros |
| **Plugin** | Diretório com `.claude-plugin/plugin.json` | **Pacote versionado** com commands, agents, skills, hooks, MCP | Distribuir um conjunto coeso |
| **Marketplace** | Repo/URL com `.claude-plugin/marketplace.json` | Catálogo de plugins instaláveis | Distribuição interna/pública |
| **Managed settings** | Caminho de sistema (IT/MDM) | Política **não sobrescrevível** pelo usuário | Controles centrais obrigatórios |

### Hierarquia de configuração (precedência decrescente)

1. **Managed settings** (organização; não podem ser sobrescritas)
2. Argumentos de linha de comando
3. `.claude/settings.local.json` (local, não versionado)
4. `.claude/settings.json` (projeto, versionado)
5. `~/.claude/settings.json` (usuário)

Regras de `deny` se acumulam e **vencem** `allow`. Managed é onde a organização **impõe** (ex.: proibir `bypassPermissions`, restringir marketplaces, exigir hooks).

Paths típicos de managed settings (confirmar na doc): Linux `/etc/claude-code/managed-settings.json`; macOS `/Library/Application Support/ClaudeCode/managed-settings.json`; Windows `C:\ProgramData\ClaudeCode\managed-settings.json`. Em ambientes corporativos, entregue via MDM/GPO/Ansible.

### Central vs por time

| Decisão | Central (plataforma/segurança) | Por time (repo) |
|---------|-------------------------------|-----------------|
| Quais **permission modes** são permitidos | ✔ managed (`disableBypassPermissionsMode`) | — |
| **Deny rules** de alto risco (`rm -rf`, `curl \| sh`, leitura de `.env`, chaves) | ✔ managed | complementar |
| Hooks de **auditoria/segurança** | ✔ managed (+ `allowManagedHooksOnly`) | hooks de qualidade do repo |
| **Marketplaces** permitidos / plugins aprovados | ✔ (`strictKnownMarketplaces`, `enabledPlugins`) | escolher entre aprovados |
| MCP servers que tocam dados sensíveis | ✔ allowlist | MCP de conveniência |
| `CLAUDE.md` do projeto, skills do domínio, commands | — | ✔ no repo |
| Subagents de revisão específicos do time | — | ✔ |
| Variáveis de ambiente e endpoints (Bedrock/Vertex/Foundry) | ✔ (gateway/credenciais) | — |

Princípio: **o que protege a organização é central e imutável; o que acelera um time é distribuído por plugin e versionado.**

### Plugins e marketplace — fluxo

```text
repo "acme-claude-marketplace"
├── .claude-plugin/marketplace.json     # catálogo
└── plugins/
    └── acme-dev-workflow/
        ├── .claude-plugin/plugin.json  # manifesto (nome, versão, descrição)
        ├── commands/  agents/  skills/
        ├── hooks/hooks.json
        └── .mcp.json
```

Instalação (dev): `/plugin marketplace add acme/claude-marketplace` → `/plugin install acme-dev-workflow@acme-marketplace`.
Distribuição automática: em `.claude/settings.json` do repo (ou managed), declarar `extraKnownMarketplaces` e `enabledPlugins` para que o time receba o plugin ao confiar no repo.

Vantagens do plugin sobre copiar arquivos: **versionamento semântico**, atualização centralizada, composição (hook+skill+MCP juntos), revisão em um lugar, supply chain controlável (marketplace allowlist).

### "Rodar seguro sem supervisão"

Para execução não supervisionada (CI, headless, agentes em lote), o pacote deve garantir:

| Controle | Mecanismo |
|----------|-----------|
| Escopo de ferramentas | `permissions.allow` mínimo + `deny` + `--allowedTools` |
| Sem prompts interativos | `--permission-mode dontAsk` (deny do não pré-aprovado) ou `acceptEdits` + allowlist; **não** `bypassPermissions` fora de sandbox |
| Guardrail determinístico | Hooks `PreToolUse` (exit 2 bloqueia) — não "prompt pedindo cuidado" |
| Limites | `--max-turns`, timeout do job, budget |
| Isolamento | Container/VM sem credenciais de produção; rede restrita |
| Auditoria | Hook `PostToolUse` → log; saída `--output-format json` |
| Reprodutibilidade | Plugin com versão pinada; modelo pinado |

### Supply-chain (ponte para D5.3)

Plugins/skills/MCP de terceiros executam código e injetam instruções no contexto. Controles: marketplace **allowlist**, pin por commit/tag, revisão de código do plugin, `allowManagedHooksOnly`, MCP allowlist, escaneamento. "Instalar o plugin mais popular" é antipadrão.

## Armadilhas de prova

| Armadilha | Resposta correta |
|-----------|------------------|
| Distribuir segurança via `CLAUDE.md` | `CLAUDE.md` é guidance; use **managed settings + hooks** |
| Cada dev copia `.claude/` manualmente | **Plugin** versionado via marketplace |
| Controle crítico em `settings.local.json`/user | Usuário pode alterar; precisa **managed** |
| Centralizar tudo (inclusive skills de domínio) | Trava velocidade; centralize só o que é risco/compliance |
| `bypassPermissions` "porque é CI" | Só em sandbox isolado; preferir `dontAsk`/allowlist + hooks |
| Marketplace público sem restrição | `strictKnownMarketplaces` + pin de versão |
| Confundir skill, subagent, hook, command | Skill = conhecimento sob demanda; subagent = contexto isolado; hook = enforcement determinístico; command = atalho de prompt |
| Hook "pede" ao modelo para obedecer | Hook é **código** que bloqueia por exit code/JSON |

## Exemplo corporativo

*Acme Pagamentos* tem 40 times. Problemas: cada time mantém `.claude/` diferente; um dev rodou `claude` com bypass em máquina com credenciais; plugin comunitário foi instalado sem revisão.

Arquitetura proposta:
- **Managed settings** (MDM): deny de secrets/destrutivos, `disableBypassPermissionsMode`, `strictKnownMarketplaces` só `acme/claude-marketplace`, hook de auditoria obrigatório.
- **Plugin `acme-dev-workflow`** (versão 1.4.0): commands `/review`, `/release-notes`, subagent `security-reviewer`, skill `acme-api-conventions`, hook de formatação.
- **Por time**: `CLAUDE.md` e skills de domínio no repo.
- **CI**: `claude -p` com `dontAsk`, allowlist e `--max-turns`.

Artefatos: [`../exemplos/claude-plugin/`](../exemplos/claude-plugin/), [`../exemplos/managed-settings.json`](../exemplos/managed-settings.json), [`../exemplos/settings.project.json`](../exemplos/settings.project.json), [`../exemplos/marketplace.json`](../exemplos/marketplace.json).

## Snippet: marketplace.json e plugin.json

```json
{
  "name": "acme-marketplace",
  "owner": { "name": "Acme Platform Engineering" },
  "plugins": [
    {
      "name": "acme-dev-workflow",
      "source": "./plugins/acme-dev-workflow",
      "description": "Review, release notes, convencoes de API e hook de auditoria"
    }
  ]
}
```

```json
{
  "name": "acme-dev-workflow",
  "version": "1.4.0",
  "description": "Workflow padrao de desenvolvimento assistido por Claude Code",
  "author": { "name": "Acme Platform Engineering" }
}
```

## Checklist

- [ ] Classificar 10 itens como central (managed) ou por time e justificar
- [ ] Explicar precedência: managed > CLI > local > projeto > usuário
- [ ] Diferenciar skill / subagent / hook / command / plugin / marketplace
- [ ] Desenhar o pacote para execução **sem supervisão** (permissões, hooks, limites, isolamento)
- [ ] Citar 3 controles de supply-chain para plugins/MCP/skills de terceiros
- [ ] Resolver 1 cenário no estilo amostra do guia

## Ver também

- [72 Agent SDK/Claude Code config](./72-agent-sdk-config.md) · [73 Accountability](./73-accountability-codigo-ia.md) · [ESTUDO.md](./ESTUDO.md)
- Foundations: `modulo-12/.../2-claude-code-configuration-workflows/` · D5.2 injeção · D5.3 supply-chain
- Guia PT: [Exam Guide v1.1](../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
