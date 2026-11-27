# Exemplos — D7 Developer Productivity and Operational Enablement

Artefatos corporativos (Acme / Nimbus / Zafir — fictícios) para as skills 7.1–7.3. Valide nomes de chaves na doc atual do Claude Code antes de usar em produção.

| Path | Skill | O quê |
|------|-------|-------|
| [`claude-plugin/`](./claude-plugin/) | 7.1 | Plugin completo: manifesto, command, subagent, skill, hooks |
| [`marketplace.json`](./marketplace.json) | 7.1 | Catálogo (vai em `.claude-plugin/marketplace.json` do repo do marketplace) |
| [`managed-settings.json`](./managed-settings.json) | 7.1/7.2 | Política central imutável (deny, sem bypass, marketplace allowlist, hooks managed) |
| [`settings.project.json`](./settings.project.json) | 7.1/7.2 | Settings por repo (versionado) |
| [`permission-modes.md`](./permission-modes.md) | 7.2 | Matriz de modos + decisão por cenário |
| [`hooks/pretooluse-guard.py`](./hooks/pretooluse-guard.py) | 7.2 | Hook que bloqueia comandos perigosos (exit 2) |
| [`claude-ci-review.yml`](./claude-ci-review.yml) | 7.2 | GitHub Actions headless: `dontAsk` + allowlist + max-turns |
| [`agent-sdk-guarded.ts`](./agent-sdk-guarded.ts) | 7.2 | Agent SDK com `canUseTool` e hooks |
| [`accountability-review-checklist.md`](./accountability-review-checklist.md) | 7.3 | Checklist de review para código AI-assisted |
| [`CODEOWNERS`](./CODEOWNERS) · [`pull_request_template.md`](./pull_request_template.md) · [`branch-protection.json`](./branch-protection.json) | 7.3 | Controles que preservam ownership humano |

Relacionado ao Foundations: `modulo-12/.../2-claude-code-configuration-workflows/exemplos/claude-md-hierarchy/`.
