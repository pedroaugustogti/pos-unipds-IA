# Permission modes — matriz de decisão

## Matriz

| Modo | Prompts | Edições | Bash | Falha | Onde usar | Onde **não** usar |
|------|---------|---------|------|-------|-----------|-------------------|
| `default` | Sim, ações sensíveis | Após aprovar | Após aprovar/allow | Pede | Dev interativo | CI (trava esperando humano) |
| `acceptEdits` | Só não-edição | Auto | Segue allow/ask/deny | Pede/nega | Dev ágil; CI com allowlist | Código crítico sem revisão em PR |
| `plan` | — | Bloqueadas | Bloqueado | — | Planejar, investigar repo, revisar abordagem | Quando a tarefa é executar |
| `auto` | Mediado por política/classificador | Política | Política | Política | Fluxos longos monitorados | Ambientes sem logs/alertas |
| `dontAsk` | Nunca | Só `allow` | Só `allow` | **Nega** | **CI/headless** (falha fechada) | Exploração aberta (nega demais) |
| `bypassPermissions` | Nunca | Tudo | Tudo | Executa | Sandbox descartável, sem segredos | Laptops, runners com credenciais, produção |

## Decisão por cenário

| Cenário | Modo | Complementos |
|---------|------|--------------|
| Dev novo explora monorepo | `plan` | Aprovar plano antes de mudar |
| Dev sênior refatora com testes | `acceptEdits` | Allowlist `npm test`; commit via PR |
| PR review automático (somente leitura) | `dontAsk` | Tools `Read/Grep/Glob`, `--max-turns 8`, saída JSON |
| Autofix de testes no CI | `acceptEdits` + `dontAsk` no job | Hook PreToolUse; job abre PR; sem push na main |
| Migração em lote em container efêmero | `bypassPermissions` (último recurso) | Sem segredos, rede restrita, snapshot descartável, `disableBypass` liberado só nesse ambiente |
| Agente de operações com política de risco | `auto` | Hooks, alertas, audit log, gate HITL no irreversível |

## Perguntas de eliminação (prova)

1. Há humano supervisionando? Se não → **não** `default`.
2. Alguma allowlist estreita é possível? Se sim → `dontAsk`.
3. O ambiente é descartável e sem segredos? Se não → **nunca** `bypassPermissions`.
4. A ação é irreversível/alto risco? → gate HITL/`ask`, independentemente do modo.
5. O controle precisa valer para toda a organização? → **managed settings**.
