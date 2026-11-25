---
name: billing-order-lookup
description: >
  Look up an Acme order via billing MCP. Use when checking order status,
  delivery, or refund eligibility before any money movement.
context: fork
allowed-tools: mcp__billing-api__lookup_order, Read
argument-hint: [ORD-#####]
---
# Billing order lookup

Order: $ARGUMENTS

1. Call MCP tool `mcp__billing-api__lookup_order` with `order_id` = `$ARGUMENTS`
2. Summarize status, total, currency, line items (≤ 8 lines)
3. Do **not** call `mcp__billing-api__process_refund` (not in allowed-tools)
4. If amount would need refund > $100, say HITL is required — do not execute refund
