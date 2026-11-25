# 03 — Get session by manifest (export → crash recovery)

**Cenário:** sessão longa crashou. Scratchpad + CASE FACTS foram exportados com `manifest.json`. Recuperar = ler manifest → pegar `session_id` → `--resume`.

| Errado | Certo |
|--------|-------|
| Confiar só na memória / chat compactado | Export + **manifest** (5.4) |
| Recomeçar do zero sem summary | `get_session_by_manifest.py` → resume + reinjetar case facts |

```powershell
# Lookup
py -3 .\get_session_by_manifest.py .\sample-export\manifest.json

# Resume pelo id do manifest
.\resume-from-manifest.ps1
```

Layout do export didático:

```text
sample-export/
  manifest.json      # session_id, paths, phase, head_sha
  case-facts.md      # L2 — do not summarize
  scratchpad.md      # ACHADOS
```

Transcript real do Claude Code: `~/.claude/projects/<cwd-slug>/<session_id>.jsonl`  
`--resume` aceita id, nome, ou path absoluto do `.jsonl`.
