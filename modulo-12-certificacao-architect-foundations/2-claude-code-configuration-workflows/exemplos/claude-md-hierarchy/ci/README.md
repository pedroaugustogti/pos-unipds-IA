# CI — Claude Code headless (prova 3.6)

## Padrões cobertos

| Padrão | Como |
|--------|------|
| Sem hang | `claude -p` / `--print` |
| JSON parseável | `--output-format json` |
| Schema | `--json-schema ci/finding-schema.json` |
| Multi-pass | Jobs **security** e **correctness** separados |
| Sessão nova | Cada job = processo novo (**sem** `--resume`) |
| Dedupe | `PREV_FINDINGS` no prompt |
| Gate | `gate_reviews.py` falha em blocker/high |

Workflow: `../.github/workflows/claude-pr-review.yml`
