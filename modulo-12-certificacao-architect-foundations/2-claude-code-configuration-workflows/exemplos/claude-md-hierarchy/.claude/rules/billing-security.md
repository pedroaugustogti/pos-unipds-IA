---
paths:
  - "apps/billing/**"
  - "**/payments*.ts"
---
# Billing security

- Never log PAN/CVV
- Price changes require `pricing.spec.ts` in the same PR
- Duplicate charge → `void_charge`, not `cancel_order`
- Show card as last4 only
