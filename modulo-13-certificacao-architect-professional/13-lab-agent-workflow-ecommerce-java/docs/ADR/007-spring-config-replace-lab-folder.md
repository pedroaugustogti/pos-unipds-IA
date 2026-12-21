# ADR-007: Substituir pasta `lab/` por Spring properties + classpath

## Status

Proposto (migração incremental).

## Contexto

O ADR-004 centralizou JSON/YAML, templates e dados mutáveis em `lab/` via `acme.lab.node-lab-root`. Isso duplica o que Spring Boot já resolve bem: **config imutável** em YAML/properties, **secrets** em `local/application-secrets.yml`, **artefatos** em `classpath:`, **estado de runtime** em diretório gravável fora do repo.

## Decisão

1. **Config estática** (ex.: `config/mcp.json`, `inbox-poll.json`, `router.json`, `models.json`) → `@ConfigurationProperties` + ficheiros em `src/main/resources/acme/` (import via `spring.config.import`), com override por env/Profile.
2. **Templates** (e-mail HTML) → `classpath:/templates/email/` no módulo que consome (MCP).
3. **Dados mutáveis** (`data/audit`, `data/cases`, `data/inbox`, harness output) → `acme.lab.data-dir` (default `${user.home}/.acme-lab-java` ou `./.acme-lab-data`), não versionados.
4. **Infra** (`db/`, `docker-compose.yml`) → `infra/` na raiz do reactor (fora do classpath Java).
5. **Secrets** → inalterado: `CLOUDFLARE_API_TOKEN`, `ANTHROPIC_API_KEY` em `local/application-secrets.yml`.
6. ~~Eliminar `node-lab-root`~~ **Feito** — pasta `lab/` removida; ADR-004 supersedido.

## Mapa de migração (ondas)

| Onda | Consumidor | De (`lab/`) | Para |
|------|------------|-------------|------|
| 1 | mcp-ecommerce-server | `config/mcp.json`, `inbox-poll` (CF account), `templates/email` | `acme.mcp.*` + `classpath:/templates/email/` |
| 2 | inbox-producer | `config/inbox-poll.json` | `acme.inbox.poll.*` |
| 3 | agent-core | `router.json`, `models.json`, policy JSON | `acme.agent.*` + classpath policy |
| 4 | app / caseflow / obs | paths `data/*` | `acme.lab.data-dir` |
| 5 | harness | `config/test/*.json`, `.eml` | `src/test/resources/harness/` |
| 6 | — | pasta `lab/` | **feito** — `infra/`, docs, secrets |

## Consequências

- Clone do repo não precisa de árvore `lab/` para MCP/inbox após onda 2–3.
- Drift lab-11: comparar YAML versionado, não JSON solto em pasta.
- Eclipse: profiles continuam; cwd deixa de importar paths relativos a `lab/`.

## Referências

- ADR-004 (legado)
- Onda 1: `acme-mcp-defaults.yml`, `EmailSendSettingsLoader` sem JSON em disco