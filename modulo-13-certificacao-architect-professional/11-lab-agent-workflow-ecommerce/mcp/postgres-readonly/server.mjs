#!/usr/bin/env node
/**
 * MCP Postgres somente leitura (auditoria de inbox e casos).
 *
 * Segurança em camadas:
 *  1. A conexão usa PG_RO_URL, que deve apontar para um role read-only (ver README).
 *  2. Cada consulta roda em transação `READ ONLY` com statement_timeout.
 *  3. Só aceita uma instrução iniciada por SELECT ou WITH, sem múltiplos comandos.
 *
 * A URL nunca é gravada no repo nem logada. Não ler .env pelo agente.
 */
import { McpServer } from "@modelcontextprotocol/sdk/server/mcp.js";
import { StdioServerTransport } from "@modelcontextprotocol/sdk/server/stdio.js";
import pg from "pg";
import { z } from "zod";

const MAX_ROWS = 200;
const STATEMENT_TIMEOUT_MS = 5000;

const connectionString = process.env.PG_RO_URL;
if (!connectionString) {
  process.stderr.write("postgres-readonly: defina PG_RO_URL (role somente leitura)\n");
  process.exit(1);
}

const pool = new pg.Pool({ connectionString, max: 2, idleTimeoutMillis: 30000 });

/**
 * Valida que a consulta é uma única instrução SELECT/WITH.
 * @param {string} sql
 */
export function assertReadOnlySql(sql) {
  const trimmed = sql.trim().replace(/;\s*$/, "");
  if (!trimmed) throw new Error("consulta vazia");
  if (trimmed.includes(";")) throw new Error("apenas uma instrução por chamada");
  if (!/^(select|with)\b/i.test(trimmed)) throw new Error("apenas SELECT ou WITH são permitidos");
  return trimmed;
}

/**
 * @param {string} sql
 * @param {unknown[]} params
 */
async function runReadOnly(sql, params = []) {
  const client = await pool.connect();
  try {
    await client.query("BEGIN READ ONLY");
    await client.query(`SET LOCAL statement_timeout = ${STATEMENT_TIMEOUT_MS}`);
    const result = await client.query(sql, params);
    await client.query("COMMIT");
    return result;
  } catch (err) {
    await client.query("ROLLBACK").catch(() => {});
    throw err;
  } finally {
    client.release();
  }
}

const server = new McpServer({ name: "postgres-readonly", version: "1.0.0" });

server.tool(
  "pg_list_tables",
  "Lista tabelas e colunas do schema public (somente leitura).",
  { schema: z.string().default("public") },
  async ({ schema }) => {
    const result = await runReadOnly(
      `SELECT table_name, column_name, data_type
         FROM information_schema.columns
        WHERE table_schema = $1
        ORDER BY table_name, ordinal_position`,
      [schema],
    );
    return { content: [{ type: "text", text: JSON.stringify(result.rows, null, 2) }] };
  },
);

server.tool(
  "pg_query_readonly",
  `Executa uma consulta SELECT/WITH em transação READ ONLY (máximo ${MAX_ROWS} linhas).`,
  { sql: z.string().min(1).max(4000) },
  async ({ sql }) => {
    const safe = assertReadOnlySql(sql);
    const result = await runReadOnly(safe);
    const rows = result.rows.slice(0, MAX_ROWS);
    const truncated = result.rows.length > MAX_ROWS;
    return {
      content: [
        {
          type: "text",
          text: JSON.stringify({ rowCount: result.rowCount, truncated, rows }, null, 2),
        },
      ],
    };
  },
);

const transport = new StdioServerTransport();
await server.connect(transport);
