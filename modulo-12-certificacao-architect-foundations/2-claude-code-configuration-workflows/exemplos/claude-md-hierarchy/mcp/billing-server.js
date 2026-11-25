#!/usr/bin/env node
/**
 * Stub MCP tool catalog for Claude Code (not a full MCP transport).
 * Register via .mcp.json → node ./mcp/billing-server.js
 */
"use strict";

const TOOLS = [
  {
    name: "lookup_order",
    description:
      "Fetch order by order_id for status/delivery. Do NOT use for refunds — use process_refund.",
    inputSchema: {
      type: "object",
      properties: { order_id: { type: "string" } },
      required: ["order_id"],
    },
  },
  {
    name: "process_refund",
    description:
      "Start refund after lookup_order. amount > 100 requires HITL on the host.",
    inputSchema: {
      type: "object",
      properties: {
        order_id: { type: "string" },
        amount: { type: "number" },
        currency: { type: "string", enum: ["USD", "BRL"] },
      },
      required: ["order_id", "amount", "currency"],
    },
  },
];

module.exports = { TOOLS };

if (require.main === module) {
  console.log(JSON.stringify({ tools: TOOLS.map((t) => t.name) }));
}
