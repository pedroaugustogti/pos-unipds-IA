---
paths:
  - "**/*.test.ts"
  - "**/*.test.tsx"
  - "**/*.spec.ts"
  - "**/*_test.py"
---
# Test file conventions (path-scoped)

- Assert behavior, not implementation details
- Name tests after the requirement / bug id when fixing regressions
- No `skip` / `xit` without linked `PROJ-*`
- Prefer small fixtures; never commit production PII dumps
