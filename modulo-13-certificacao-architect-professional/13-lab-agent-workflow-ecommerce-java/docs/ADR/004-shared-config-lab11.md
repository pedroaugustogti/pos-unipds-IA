# ADR-004: Configuração e dados compartilhados no lab 11

## Status

Aceito.

## Contexto

Harness, política HITL, modelos/preços, templates de e-mail, harness EML e audit paths nasceram no lab 11. Duplicar em lab 13 aumenta drift e falsos verdes no acerto.

## Decisão

`acme.lab.node-lab-root` (default `../11-lab-agent-workflow-ecommerce`) como fonte para:

| Recurso | Caminho |
|---------|---------|
| Casos harness | `config/test/acerto-cases.json` |
| Política refund | `policy/hitl-refund.yaml` |
| Preços/modelos | `config/models.json` |
| Router | `config/router.json` |
| Reliability | `config/model-reliability.json` |
| Saída casos/audit | `data/cases/`, `data/audit/` |
| Templates e-mail (MCP) | via `node-lab-root` no server MCP |

Override: `ACME_NODE_LAB_ROOT`.

## Consequências

- CI e dev precisam do lab 11 no clone (ou path explícito).
- Lab 13 foca runtime Java; mudanças de contrato de casos continuam no 11.

## Referências

- `LabProperties`, README env vars