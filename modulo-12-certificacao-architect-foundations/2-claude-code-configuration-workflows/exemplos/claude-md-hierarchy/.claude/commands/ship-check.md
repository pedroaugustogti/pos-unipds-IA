---
description: Run lint and tests before opening a PR
disable-model-invocation: true
context: fork
allowed-tools: Bash(pnpm lint), Bash(pnpm test *), Bash(pnpm --filter *), Read
argument-hint: [optional-filter]
---
# /ship-check

Filter: $ARGUMENTS

1. `pnpm lint`
2. `pnpm test` (or `pnpm --filter $ARGUMENTS test` if filter set)
3. Report failures honestly — do not invent green
4. Return ≤ 15 lines: pass/fail + top failures (no full log dump)
