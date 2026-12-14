#!/usr/bin/env node
/**
 * MCP ecommerce (stdio) — tools contra Postgres EverShop (lab 12).
 * Conexão: config/infra.json → postgresEvershop
 * Audit: ecommerce_obs.process_events · Idempotência: ecommerce_inbox.email_send_idempotency
 */
import { McpServer } from "@modelcontextprotocol/sdk/server/mcp.js";
import { StdioServerTransport } from "@modelcontextprotocol/sdk/server/stdio.js";
import { loadMcpConfig } from "./config/load-config.mjs";
import { initEvershopPool } from "./db/pool.mjs";
import { createAuditor } from "./lib/mcp-audit.mjs";
import { registerEcommerceTools } from "./tools/register.mjs";

const config = await loadMcpConfig();
initEvershopPool(config);

const server = new McpServer({
  name: config.server.name,
  version: config.server.version,
});

registerEcommerceTools(server, {
  audit: createAuditor(config.obsPostgres),
  deliverySlaDays: config.support.deliverySlaDays,
  emailSend: config.emailSend,
  inboxPostgres: config.inboxPostgres,
});

const transport = new StdioServerTransport();
await server.connect(transport);
