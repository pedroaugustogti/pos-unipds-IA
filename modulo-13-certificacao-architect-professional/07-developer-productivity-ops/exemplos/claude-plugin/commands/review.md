---
description: Revisa o diff atual com foco em seguranca, corretude e convencoes Acme
allowed-tools: Read, Grep, Glob, Bash(git diff:*), Bash(git log:*)
argument-hint: [base-branch]
---

Revise as mudancas em relacao a `${1:-main}`.

1. Rode `git diff ${1:-main}...HEAD`.
2. Delegue a analise de seguranca ao subagent `security-reviewer`.
3. Verifique aderencia a skill `acme-api-conventions`.
4. Saida: tabela `severidade | arquivo:linha | problema | sugestao`.
5. Termine com a secao **Atestacao**: liste o que um humano precisa confirmar antes do merge.
   Nao aprove nem faca merge; voce e apoio ao revisor humano.
