#!/usr/bin/env node
/**
 * CLI da política HITL de refund (fonte única para hooks e SDK).
 *
 *   echo '{"order_id":"ORD-2002","amount_cents":25000,"reason_id":"defect","currency":"BRL"}' \
 *     | node mcp/scripts/refund-gate.mjs gate
 *     → stdout JSON {decision, canExecute, exposure_cents, reason}; exit 0 se pode, 2 se bloqueia
 *
 *   node mcp/scripts/refund-gate.mjs approve --order ORD-2002 --amount 25000 --reason defect \
 *     --approver "Nome do aprovador finance_ops" [--ttl-hours 24]
 *     → grava data/approvals/ORD-2002.json. Rodar SOMENTE por humano, fora do agente.
 */
import { createInterface } from "node:readline/promises";
import { stdin, stdout, argv, exit } from "node:process";
import { fileURLToPath } from "node:url";
import { dirname, resolve } from "node:path";
import {

  evaluateRefundDecision,
  loadRefundPolicy,
  readApproval,
  writeApproval,
} from "../src/domain/refund-policy.mjs";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "../..");

function fail(msg, code = 2) {
  process.stderr.write(msg + "\n");
  exit(code);
}

async function readStdinJson() {
  let raw = "";
  for await (const chunk of stdin) raw += chunk;
  try {
    return JSON.parse(raw || "{}");
  } catch {
    fail("gate: stdin não é JSON válido (bloqueado por segurança)");
  }
}

async function cmdGate() {
  const input = await readStdinJson();
  const args = {
    order_id: String(input.order_id ?? ""),
    amount_cents: Number(input.amount_cents),
    reason_id: String(input.reason_id ?? ""),
    currency: String(input.currency || "BRL"),
  };
  if (!args.order_id || !Number.isInteger(args.amount_cents) || args.amount_cents <= 0 || !args.reason_id) {
    fail("gate: order_id, amount_cents (int > 0) e reason_id são obrigatórios");
  }
  const policy = loadRefundPolicy(root);
  // refunded_before_cents: o hook não acessa o banco. O servidor MCP recalcula com o histórico real.
  const result = evaluateRefundDecision({
    policy,
    args,
    refunded_before_cents: Number(input.refunded_before_cents ?? 0),
    approval: readApproval(root, args.order_id),
  });
  stdout.write(JSON.stringify(result) + "\n");
  exit(result.canExecute ? 0 : 2);
}

async function cmdApprove() {
  const get = (k) => {
    const i = argv.indexOf(`--${k}`);
    return i > -1 ? argv[i + 1] : undefined;
  };
  const order = get("order");
  const amount = Number(get("amount"));
  const reason = get("reason");
  const approver = get("approver");
  const ttl = Number(get("ttl-hours") ?? 24);
  if (!order || !Number.isInteger(amount) || amount <= 0 || !reason || !approver) {
    fail("uso: approve --order ORD --amount CENTS --reason ID --approver NOME [--ttl-hours 24]");
  }
  const rl = createInterface({ input: stdin, output: stdout });
  const answer = (await rl.question(
    `Aprovar refund ${order} / ${amount} cents / ${reason} (expira em ${ttl}h)? [digite APROVAR]: `,
  )).trim();
  rl.close();
  if (answer !== "APROVAR") fail("aprovação cancelada", 1);
  const { path, data } = writeApproval(root, {
    order_id: order,
    amount_cents: amount,
    reason_id: reason,
    approver,
    ttl_hours: ttl,
  });
  stdout.write(`aprovação gravada: ${path}\nexpires_at=${data.expires_at} args_hash=${data.args_hash}\n`);
}

const cmd = argv[2];
if (cmd === "gate") await cmdGate();
else if (cmd === "approve") await cmdApprove();
else fail("uso: refund-gate.mjs gate|approve");


