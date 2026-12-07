# 7.2 — Configuração Agent SDK e Claude Code

> **CCAR-P · D7 Dev Productivity (8%) · Skill 7.2** — *Agent SDK and Claude Code Configuration*
> Fonte: Exam Guide v1.1 (7 dez 2026) + docs Claude Code / Agent SDK (permissions, hooks, headless, subagents)
> Nota: nomes de opções seguem a doc na data de escrita; **confirme na doc atual**.

## Objetivo

Configurar **permission modes** (`default`, `acceptEdits`, `plan`, `auto`, `dontAsk`, `bypassPermissions`), **hooks**, **subagents** e execução **headless/CI** de forma que o agente opere **dentro de guardrails** — escolhendo o menor privilégio que ainda cumpre a tarefa.

## Conceitos-chave

### Permission modes

| Modo | Comportamento | Quando usar | Risco |
|------|---------------|-------------|-------|
| `default` | Pede aprovação para ações sensíveis (edições, bash não permitido) | Dev interativo, exploração | Baixo; fadiga de aprovação |
| `acceptEdits` | Aprova edições de arquivo automaticamente; demais ações seguem regras | Dev confiando em edições, CI com allowlist de bash | Médio: edições sem revisão (usar git/PR) |
| `plan` | **Somente leitura/planejamento**; não executa mudanças até aprovação do plano | Tarefas arriscadas, revisão de abordagem, onboarding em repo novo | Baixo |
| `auto` | Aprovação automática mediada por classificador/política de segurança (menos prompts que `default`, mantendo checagem) | Fluxos longos com guardrails e monitoração | Médio: depende da qualidade da política |
| `dontAsk` | **Nunca pergunta**: o que não está pré-aprovado em `allow` é **negado** | **CI/headless** com allowlist explícita | Baixo se allowlist estreita (falha fechada) |
| `bypassPermissions` | **Ignora prompts de permissão** (todas as ferramentas liberadas) | Somente em **sandbox/container descartável** sem credenciais sensíveis | **Alto** — evitar; desabilitável via managed |

Regra de ouro: **"sem humano no loop" ≠ `bypassPermissions`**. Para não supervisionado prefira `dontAsk` + allowlist estreita + hooks (falha fechada). Se `bypassPermissions` for inevitável, combine com isolamento de rede/credenciais.

### Regras de permissão (allow / ask / deny)

```json
{
  "permissions": {
    "defaultMode": "acceptEdits",
    "allow": ["Bash(npm run test:*)", "Bash(git diff:*)", "Read(src/**)"],
    "ask":   ["Bash(git push:*)"],
    "deny":  ["Read(./.env*)", "Bash(curl:*)", "Bash(rm -rf:*)", "WebFetch"],
    "disableBypassPermissionsMode": "disable"
  }
}
```

- Avaliação: **deny > ask > allow**; deny sempre vence.
- Especificar por ferramenta e padrão (`Tool(padrão)`).
- `disableBypassPermissionsMode` em **managed** impede que alguém ative o bypass.

### Hooks — enforcement determinístico

| Evento | Uso típico |
|--------|-----------|
| `PreToolUse` | Bloquear/ajustar chamada **antes** (policy, validação) — exit 2 ou JSON `permissionDecision: deny` |
| `PostToolUse` | Formatar, rodar lint, auditar, registrar |
| `UserPromptSubmit` | Injetar contexto, validar prompt |
| `Stop` / `SubagentStop` | Exigir testes verdes antes de encerrar |
| `SessionStart` / `Notification` | Preparar ambiente, notificar |

Hook = **código fora do modelo**. Diferença-chave da prova: prompt/`CLAUDE.md` é **guidance probabilístico**; hook/permissão é **enforcement determinístico**. Hooks `PreToolUse` continuam sendo avaliados mesmo quando o modo reduz prompts — por isso são a camada de segurança para modos permissivos.

Contrato básico de hook (comando shell): recebe JSON em stdin (`tool_name`, `tool_input`, `session_id`, …); **exit 0** = segue; **exit 2** = bloqueia e devolve stderr ao modelo.

### Subagents

- Definidos em `.claude/agents/*.md` (YAML front-matter: `name`, `description`, `tools`, `model`) ou programaticamente no SDK (`agents`).
- **Contexto isolado**; retornam resumo ao principal.
- **Least privilege por subagente**: revisor com `Read, Grep, Glob` (sem `Bash`/`Edit`).
- Permission mode do pai pode ser **herdado** — um pai em `bypassPermissions` propaga risco; verifique.

### Headless / CI

```bash
claude -p "Revise o diff e liste riscos de segurança" \
  --permission-mode dontAsk \
  --allowedTools "Read" "Grep" "Bash(git diff:*)" \
  --max-turns 8 \
  --output-format json
```

| Aspecto | Prática |
|---------|---------|
| Não interativo | `-p/--print`; saída `json`/`stream-json` para parsing |
| Falha fechada | `dontAsk` + allowlist |
| Limites | `--max-turns`, timeout do job, budget por run |
| Segredos | Secrets do CI, **nunca** no prompt; conta de serviço de menor privilégio |
| Isolamento | Runner efêmero; sem acesso a produção |
| Idempotência | Reexecução segura; comentários de PR com marcador |
| Auditoria | Armazenar transcript/JSON como artefato |
| Modelo | Pinado por snapshot; superfície via env (Bedrock/Vertex/Foundry) se exigido |

### Agent SDK (TypeScript/Python)

```ts
import { query } from "@anthropic-ai/claude-agent-sdk";

for await (const msg of query({
  prompt: "Corrija os testes falhando em src/payments",
  options: {
    permissionMode: "acceptEdits",
    allowedTools: ["Read", "Edit", "Grep", "Bash(npm run test:*)"],
    disallowedTools: ["WebFetch"],
    maxTurns: 15,
    settingSources: ["project"],          // carrega .claude/settings.json do repo
    hooks: {
      PreToolUse: [{
        matcher: "Bash",
        hooks: [async (input) => {
          const cmd = (input as any).tool_input?.command ?? "";
          if (/rm\s+-rf|curl\s|\.env/.test(cmd))
            return { hookSpecificOutput: { hookEventName: "PreToolUse",
                     permissionDecision: "deny",
                     permissionDecisionReason: "comando bloqueado pela politica" } };
          return {};
        }],
      }],
    },
  },
})) { if (msg.type === "result") console.log(msg.result); }
```

`canUseTool` (callback) permite decisão programática por chamada (ex.: aprovar via sistema de tickets). Opções variam entre TS e Python (`ClaudeAgentOptions`); confira a doc.

### Árvore de decisão (qual modo?)

```text
Humano supervisiona em tempo real?
├─ Sim ── explorar/planejar? ── plan
│        ├ confiável em edições? ── acceptEdits
│        └ caso contrário ── default
└─ Não (CI/batch)
   ├ allowlist estreita possível? ── dontAsk  ✔ (preferido)
   ├ política/classificador + monitoração? ── auto (com hooks e logs)
   └ sandbox descartável sem segredos? ── bypassPermissions (último recurso)
```

## Armadilhas de prova

| Armadilha | Resposta correta |
|-----------|------------------|
| "CI precisa de `bypassPermissions` senão trava" | `dontAsk` + allowlist resolve sem prompts |
| Guardrail só no system prompt/`CLAUDE.md` | Hook/permission deny (determinístico) |
| `acceptEdits` aprova **bash** também | Não: só edições; bash segue regras |
| `plan` executa mudanças | Não: planeja, exige aprovação para agir |
| Subagent herda tudo | Restringir `tools`; atenção à herança do modo |
| Deny em `settings.local.json` como controle de org | Usuário altera; usar **managed** |
| Segredos no prompt do CI | Variáveis do runner / secret manager |
| Sem `--max-turns` em headless | Loop sem fim = custo e risco |
| Confundir `dontAsk` com "aprovar tudo" | É o oposto: **nega** o não pré-aprovado |

## Exemplo corporativo

*Nimbus Logística* quer um job de PR review automático e outro que corrige testes quebrados.

- **Review (somente leitura)**: `dontAsk`, tools `Read/Grep/Glob` + `git diff`, saída JSON → comentário no PR. Sem `Edit`/`Bash` livre.
- **Autofix**: `acceptEdits`, allowlist `npm test`, hook `PreToolUse` bloqueando `curl`, `.env`, `git push --force`; job abre **PR** (nunca commit direto na main); `--max-turns 15`.
- **Managed**: `disableBypassPermissionsMode`, hook de auditoria, deny de secrets.
- **Runner**: container efêmero, rede só ao registry e à API do modelo.

Artefatos: [`../exemplos/claude-ci-review.yml`](../exemplos/claude-ci-review.yml), [`../exemplos/hooks/pretooluse-guard.py`](../exemplos/hooks/pretooluse-guard.py), [`../exemplos/agent-sdk-guarded.ts`](../exemplos/agent-sdk-guarded.ts), [`../exemplos/permission-modes.md`](../exemplos/permission-modes.md).

## Checklist

- [ ] Descrever os 6 permission modes e risco de cada
- [ ] Escolher o modo para 4 cenários (dev, plano, CI review, CI autofix)
- [ ] Escrever deny rules e 1 hook `PreToolUse` que bloqueia comando perigoso
- [ ] Explicar por que hook/permission ≠ prompt (enforcement)
- [ ] Montar comando headless com `--permission-mode`, `--allowedTools`, `--max-turns`
- [ ] Citar como impedir `bypassPermissions` na organização (managed)

## Ver também

- [71 Packaging](./71-packaging-workflows.md) · [73 Accountability](./73-accountability-codigo-ia.md) · [ESTUDO.md](./ESTUDO.md)
- Foundations: `modulo-12/1-agentic-architecture-orchestration/conteudo/15-agent-sdk-hooks.md` · `2-claude-code-configuration-workflows/` (plan vs direct, CI)
- D5.4 HITL · D3.1 least privilege
- Guia PT: [Exam Guide v1.1](../../09-certificado/Claude_Certified_Architect_Professional_Exam_Guide_Updated_Dec_7_PT-BR.md)
