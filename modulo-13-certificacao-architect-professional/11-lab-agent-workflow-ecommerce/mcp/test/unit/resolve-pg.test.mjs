import assert from "node:assert/strict";
import {
  resolvePostgresPassword,
  withResolvedPassword,
} from "../../../lib/resolve-pg.mjs";

{
  const pg = { passwordEnv: "TEST_PG_PASS" };
  assert.throws(
    () => resolvePostgresPassword(pg, {}),
    /TEST_PG_PASS ausente/,
  );
}

{
  const pg = { passwordEnv: "TEST_PG_PASS" };
  assert.equal(
    resolvePostgresPassword(pg, { TEST_PG_PASS: "s3cret" }),
    "s3cret",
  );
}

{
  const pg = { password: "lab", passwordEnv: "X" };
  assert.throws(
    () => resolvePostgresPassword(pg, { X: "ok" }),
    /plaintext/,
  );
}

{
  const resolved = withResolvedPassword(
    {
      host: "localhost",
      port: 5434,
      database: "db",
      user: "u",
      passwordEnv: "P",
      ssl: false,
    },
    { P: "pw" },
  );
  assert.equal(resolved.password, "pw");
  assert.equal(resolved.port, 5434);
}

console.log(JSON.stringify({ ok: true, suite: "resolve-pg" }));
