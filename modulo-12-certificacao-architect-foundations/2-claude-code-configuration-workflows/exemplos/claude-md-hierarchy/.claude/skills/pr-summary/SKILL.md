---
name: pr-summary
description: Summarize a PR with gh. Use when asked for a pull request summary.
context: fork
allowed-tools: Bash(gh pr *), Bash(gh pr view *), Bash(gh pr diff *), Read
argument-hint: [pr-number]
---
# PR Summary

PR: $ARGUMENTS

1. `gh pr view $ARGUMENTS --json title,body,files,author`
2. `gh pr diff $ARGUMENTS`
3. Output ≤ 10 lines: what changed, risk, test checklist
