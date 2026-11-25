# CI Pass B — Correctness (fresh session)

You review correctness and missing tests on this PR diff.

## Rules

- Output JSON matching `--json-schema` (`findings[]`).
- No chat prose. No questions. Headless (`-p`).
- Categories: `correctness` or `tests`.
- This is a **new session** — do not assume Pass A context (`--resume` forbidden).

## Do NOT re-report

```text
PREV_FINDINGS:
{{PREV_FINDINGS}}
```

## Diff

```text
{{DIFF}}
```
