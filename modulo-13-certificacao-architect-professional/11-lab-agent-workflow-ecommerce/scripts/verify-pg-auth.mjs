#!/usr/bin/env node
import pg from "pg";
import { loadMcpConfig } from "../mcp/src/config/load-config.mjs";

const c = await loadMcpConfig();
const inbox = new pg.Client({
  host: c.inboxPostgres.host,
  port: c.inboxPostgres.port,
  user: c.inboxPostgres.user,
  password: c.inboxPostgres.password,
  database: c.inboxPostgres.database,
});
const shop = new pg.Client({
  host: c.postgres.host,
  port: c.postgres.port,
  user: c.postgres.user,
  password: c.postgres.password,
  database: c.postgres.database,
});

await inbox.connect();
await shop.connect();
const ia = await inbox.query(
  "select current_database() as db, current_user as u",
);
const ib = await shop.query(
  "select current_database() as db, (select count(*)::int from admin_user) as admins",
);
await inbox.end();
await shop.end();

console.log(
  JSON.stringify({
    ok: true,
    inbox: ia.rows[0],
    evershop: ib.rows[0],
    passLen: {
      inbox: c.inboxPostgres.password.length,
      evershop: c.postgres.password.length,
    },
  }),
);
