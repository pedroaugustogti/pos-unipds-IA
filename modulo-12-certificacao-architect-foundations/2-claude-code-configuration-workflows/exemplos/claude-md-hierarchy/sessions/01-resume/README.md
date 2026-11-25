# 01 — `claude --resume`

**Cenário:** sessão `billing-refund-trace` já mapeou `apps/billing` refunds. Só mudou: limite auto-refund agora é `$75` (era `$100`).

| Errado | Certo |
|--------|-------|
| Start fresh e re-explorar tudo | `--resume` + diga o que mudou |
| `--resume` do job implement no review CI | Session nova no review |

```powershell
# Picker
claude --resume

# Por nome / id
claude --resume billing-refund-trace

# Headless: continua a mesma sessão
claude -p --resume billing-refund-trace "$(Get-Content -Raw .\delta-prompt.md)"
```

Ou rode `.\resume.ps1`.
