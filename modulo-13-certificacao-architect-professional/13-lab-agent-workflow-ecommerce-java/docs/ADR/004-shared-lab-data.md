# ADR-004: Configuração e dados em `lab/`

**Status:** Supersedido por [ADR-007](007-spring-config-replace-lab-folder.md) (dez/2026). A pasta `lab/` foi removida do reactor.

## Decisão histórica

Centralizar JSON, templates e `data/` sob `acme.lab.node-lab-root` (`../lab`).

## Substituto atual

| Antes | Agora |
|-------|--------|
| `lab/config/*` | `*-defaults.yml` + `classpath:` nos módulos |
| `lab/data/*` | `acme.lab.data-dir` (default `~/.acme-lab-java`) |
| `lab/docker-compose.yml`, `lab/db/` | [`infra/`](../../infra/README.md) |
| `lab/.env` | `local/.env` + `infra/.env` (compose) |

Ver [ADR-007](007-spring-config-replace-lab-folder.md) e [infra/README.md](../../infra/README.md).