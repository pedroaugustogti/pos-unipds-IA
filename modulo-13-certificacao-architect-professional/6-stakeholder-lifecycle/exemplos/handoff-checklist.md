# Checklist de handoff operacional — sistema Claude

Serviço: ____________  Versão: ______  Data: ______  Entrega: ______ → Recebe: ______

Regra: item **bloqueante** (🔴) sem resposta impede aceite pela Operação.

## 1. Escopo e premissas
- [ ] 🔴 Objetivo e **o que o agente NÃO faz**; fronteira humano × Claude
- [ ] 🔴 Premissas numeradas (volume, tamanho de doc, idioma, região) **com sinal de violação** (métrica/alerta)
- [ ] Modelo/snapshot **pinado** + data de revisão de depreciação
- [ ] SLOs e métricas acordadas (ver memo de SLA)

## 2. Dependências
- [ ] 🔴 Lista de dependências (API/superfície, MCP, tools, índice, IdP, filas) com **dono, SLA, contato**
- [ ] 🔴 Fallback/degradação por dependência
- [ ] Limites de rate/quota e plano de aumento

## 3. Segredos e acesso
- [ ] 🔴 Onde estão os segredos, quem rotaciona, break-glass
- [ ] Privilégio mínimo por tool/subagente documentado
- [ ] Contas de serviço e escopos

## 4. Configuração
- [ ] Prompts/skills/hooks versionados em repositório
- [ ] `settings.json` / managed settings, flags, thresholds
- [ ] Parâmetros: `max_tokens`, cache TTL, tier por rota

## 5. Observabilidade
- [ ] 🔴 Dashboards: TTFT, tokens in/out, cache hit rate, 429/5xx, custo, **qualidade**
- [ ] 🔴 Alertas com threshold e destino (on-call)
- [ ] Traces ponta a ponta (request → tool → resposta)
- [ ] Retenção de logs/auditoria alinhada à compliance

## 6. Runbooks (1 por alerta)
- [ ] 🔴 429 / rate limit
- [ ] 🔴 Queda de qualidade (rollback de prompt/modelo)
- [ ] Latência alta · tool duplicando side effect · suspeita de injeção · estouro de custo · segredo expirado
- [ ] 🔴 **Kill switch** e modo manual

## 7. Qualidade e mudanças
- [ ] Golden set, rubrica, cadência, limiares de release
- [ ] Processo de release: canary, rollback, janela, aprovações
- [ ] Plano de migração de versão de modelo (re-baseline)

## 8. Governança e responsabilidade
- [ ] 🔴 RACI + on-call + escalonamento L1/L2/L3 + contato do fornecedor
- [ ] ADRs relevantes linkados
- [ ] Riscos residuais com dono e gatilho
- [ ] Evidências de compliance (audit log, PII, residência)

## 9. Transferência
- [ ] Walkthrough realizado com a Operação (data/ata)
- [ ] Simulação de incidente (game day) concluída
- [ ] Aceite formal assinado

**Resultado:** ☐ Aceito ☐ Aceito com pendências (prazo) ☐ Rejeitado — bloqueantes: ____________
