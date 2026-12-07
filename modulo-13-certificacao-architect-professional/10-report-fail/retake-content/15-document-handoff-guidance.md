# P2.15 — Documentar arquitetura e handoff (**50%**)

> Skill **6.3** · [`63-handoff-operacional.md`](../../06-stakeholder-lifecycle/conteudo/63-handoff-operacional.md)

## Cola — handoff completo

| Bloco | Deve incluir |
|-------|--------------|
| Arquitetura | Diagrama e2e, superfícies, agents/tools |
| Runbook | Falhas comuns, rollback, kill switch |
| Observabilidade | Dashboards, alertas, `trace_id` |
| Segurança | Segredos, scopes, contacts |
| Eval/gates | Golden set, thresholds de release |
| Ownership | Quem on-call, quem muda prompt/modelo |
| Config | Versões de prompt, modelo, plugins |

## Armadilhas

- Entregar só código sem runbook  
- Handoff sem quem aprova mudança de system prompt  
- Faltar procedimento de incidente (loop/custo)  

## Autoteste

1. Liste 5 itens que faltam se o ops só recebe o repo.  
2. Onde vive a versão “canônica” do system prompt?
