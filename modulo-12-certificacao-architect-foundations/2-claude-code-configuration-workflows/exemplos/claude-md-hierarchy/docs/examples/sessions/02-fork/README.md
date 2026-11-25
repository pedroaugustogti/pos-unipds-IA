# 02 — session fork (`--fork-session` / `/fork`)

**Cenário:** mesma análise de race em `apps/billing` — testar **A** (mutex) vs **B** (queue) sem poluir a sessão original.

| Errado | Certo |
|--------|-------|
| Editar a sessão única e “desfazer” | Fork → ramo A e ramo B |
| `context: fork` em skill (≠ isto) | `--fork-session` herda history da conversa |

```powershell
# Cópia com novo session_id (original intacto)
claude --resume billing-race-analysis --fork-session

# Dois ramos headless a partir do mesmo pai
.\fork-two-approaches.ps1
```

Dentro da UI: `/fork` (background) ou `/branch`.

**Prova:** fork = duas abordagens a partir da **mesma** análise; fresh = files mudaram demais.
