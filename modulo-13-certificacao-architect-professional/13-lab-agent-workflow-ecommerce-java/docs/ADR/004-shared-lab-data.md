# ADR-004: Configuração e dados em `lab/`

## Status

Aceito.

## Contexto

Runtime Java precisa de JSON/YAML, templates, harness `.eml`, SQL e compose sem depender de outro repositório no classpath de dev.

## Decisão

`acme.lab.node-lab-root` (default `../lab` em módulos Maven; Eclipse `lab/`) aponta para:

| Recurso | Caminho |
|---------|---------|
| Casos harness | `config/test/acerto-cases.json` |
| Política refund | `policy/hitl-refund.yaml` / `.json` |
| Preços/modelos | `config/models.json` |
| Router | `config/router.json` |
| Reliability | `config/model-reliability.json` |
| Saída casos/audit | `data/cases/`, `data/audit/` |
| Templates e-mail (MCP) | `templates/email/` |
| Infra SQL | `db/` |
| Compose inbox/Kafka | `docker-compose.yml` |

Override: `ACME_NODE_LAB_ROOT`. Secrets: `lab/.env` → `local/application-secrets.yml` via script.

## Consequências

- Um clone do lab 13 basta para dev Java (EverShop continua opcional no módulo 12).
- Mudanças de contrato de harness editam `lab/config/`.

## Referências

- `LabProperties`, [lab/README.md](../../lab/README.md)