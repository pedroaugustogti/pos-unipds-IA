# Guardião — aplicação do Ex.6

O fechamento da Amplitude escala um **formato** já aprovado. No Guardião o equivalente é escalar o **corpus RAG** e o prompt por papel — não treinar o monorepo.

| Origem (Ex.6) | Destino (M8) |
|---------------|----------------|
| JSONL de 3.000 com limpeza | Índice maior sem largar dedup e PII |
| Assistente que classifica domínio | Ramo do LangGraph antes da tool |
| Verificação com o harness do Ex.5 | `qa_validate` depois de reindexar |
| Template de prompt | [`prompt.md`](./prompt.md) |

Base: [`aplicacao.md`](../../../../modulo-09-exemplo-1-decision-framework/docs/exemplo_real/01-guardiao/aplicacao.md)  
Avaliação: [`aplicacao.md`](../../../../modulo-09-exemplo-5-avaliacao-modelos/docs/exemplo_real/01-guardiao/aplicacao.md)

| Hipótese | Decisão |
|----------|---------|
| Modelo único treinado no repo Guardião | **Não** |
| Decidir → limpar corpus → prompt → medir → escalar → medir de novo | **Sim** |

M8: [`modulo-08-exemplo-pratico-guardiao-familia-agents`](../../../../modulo-08-exemplo-pratico-guardiao-familia-agents/)  
Aula: [`../`](../../../) · Relatório: [`RELATORIO_DIDATICO_AULA.md`](../../exemplo_aula/RELATORIO_DIDATICO_AULA.md)
