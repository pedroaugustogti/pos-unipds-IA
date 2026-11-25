# Coding standards

- TypeScript strict; new `any` only with `// rationale:` on the line
- Keep I/O at boundaries; domain logic pure when practical
- Names: `calculateTax`, `orderTotalUsd` — no `tmp` / `data2`
- API errors: `{ code, message, retryable }`
