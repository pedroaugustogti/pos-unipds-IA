---
description: Valida pipeline E2E (assert + report) para um runId
argument-hint: "<runId>"
---

Execute a validação E2E do run **$ARGUMENTS**:

1. `npm run inbox:e2e:assert -- $ARGUMENTS`
2. `npm run inbox:e2e:report -- $ARGUMENTS`
3. Resuma gaps, tools roteadas e tokens do relatório em `data/e2e-reports/`.
