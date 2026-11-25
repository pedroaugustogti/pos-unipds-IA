# CI Pass A — Security (fresh session)

You review ONLY security issues on this PR diff.

## Rules

- Output JSON matching the provided `--json-schema` (`findings[]`).
- No chat prose. No questions. Headless (`-p`) — do not wait for input.
- Prefer few high-signal findings over noise.
- Categories allowed here: `security` only.

## Do NOT re-report

Previous findings already posted (do not duplicate):

```text
PREV_FINDINGS:
{{PREV_FINDINGS}}
```

## Diff

```text
{{DIFF}}
```
