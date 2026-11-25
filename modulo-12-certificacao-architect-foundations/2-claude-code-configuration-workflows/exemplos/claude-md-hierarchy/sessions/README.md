# Sessions — resume / fork / manifest (prova 1.7 + 5.4)

| Caso | Quando | Pasta |
|------|--------|-------|
| `--resume` | Contexto ainda verdadeiro; mudou 1 detalhe | [`01-resume/`](./01-resume/) |
| `--fork-session` | Duas abordagens a partir da mesma análise | [`02-fork/`](./02-fork/) |
| Manifest → resume | Crash / handoff: achar `session_id` no export | [`03-manifest/`](./03-manifest/) |

**Não** use `--resume` entre implement e review CI (3.6) — jobs frescos.

≠ `context: fork` em skill (isola subagent sem history). Aqui = **sessão CLI**.
