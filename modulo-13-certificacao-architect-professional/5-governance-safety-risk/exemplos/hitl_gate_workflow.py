"""Workflow de 6 passos com gate HITL só no irreversível (D5 · 5.4, Amostra 3).

    python hitl_gate_workflow.py

Princípios:
- Gate pré-execução APENAS em change_billing_plan.
- Aprovação vinculada ao hash da ação exata (tool + args).
- E-mail travado no endereço cadastrado (controle determinístico).
- update_contacts sem gate, mas com audit log com valor anterior (reversível).
- Timeout => rejeita (default seguro). Idempotency key evita cobrança duplicada.
"""
from __future__ import annotations

import hashlib
import json
import time
from dataclasses import dataclass, field

GATED_TOOLS = {"change_billing_plan"}          # irreversível pelo agente
APPROVAL_TTL_S = 900


class PolicyDenied(Exception): ...


@dataclass
class Account:
    id: str
    email: str
    contacts: dict
    plan: str = "basic"


DB = {"A-1": Account("A-1", "titular@cliente.example", {"phone": "+55 11 90000-0000"})}
AUDIT: list[dict] = []
APPROVALS: dict[str, dict] = {}                # hash -> {status, ts, approver}
BILLING_DONE: set[str] = set()                 # idempotency keys


def audit(event: str, **kw):
    AUDIT.append({"ts": time.time(), "event": event, **kw})


def action_hash(tool: str, args: dict) -> str:
    return hashlib.sha256(json.dumps([tool, args], sort_keys=True).encode()).hexdigest()[:16]


# ---------- tools ----------
def read_request(req_id): return {"id": req_id, "account": "A-1", "new_plan": "pro", "new_phone": "+55 11 98888-0000"}
def lookup_account(acc_id): return DB[acc_id]
def draft_plan(acc, req): return {"account": acc.id, "from": acc.plan, "to": req["new_plan"]}


def update_contacts(acc_id, phone):
    acc = DB[acc_id]
    if acc.contacts.get("phone") == phone:   # idempotente na retomada
        return
    audit("update_contacts", account=acc_id, before=dict(acc.contacts), after={"phone": phone})  # reversível
    acc.contacts["phone"] = phone


def change_billing_plan(acc_id, new_plan, idem_key):
    if idem_key in BILLING_DONE:                 # retry seguro
        return "already_applied"
    DB[acc_id].plan = new_plan
    BILLING_DONE.add(idem_key)
    audit("change_billing_plan", account=acc_id, plan=new_plan, prorated_charge=True)
    return "applied"


def send_confirmation_email(acc_id, to, body):
    if to != DB[acc_id].email:                   # allowlist determinística
        raise PolicyDenied(f"destinatário {to!r} não cadastrado")
    audit("send_email", account=acc_id, to=to)


# ---------- gate ----------
def gate(tool: str, args: dict):
    """Retorna None se pode executar; senão levanta PendingApproval."""
    if tool not in GATED_TOOLS:
        return
    h = action_hash(tool, args)
    ap = APPROVALS.get(h)
    if ap and ap["status"] == "approved" and time.time() - ap["ts"] < APPROVAL_TTL_S:
        return
    if ap and ap["status"] == "rejected":
        raise PolicyDenied("ação rejeitada pelo aprovador")
    APPROVALS.setdefault(h, {"status": "pending", "ts": time.time()})
    raise PendingApproval(h, tool, args)


class PendingApproval(Exception):
    def __init__(self, h, tool, args):
        super().__init__(f"AGUARDANDO APROVAÇÃO [{h}] {tool} {args}")
        self.hash, self.tool, self.action_args = h, tool, args


def human_approve(h: str, approver: str):
    APPROVALS[h].update(status="approved", ts=time.time(), approver=approver)
    audit("approval", hash=h, approver=approver)


# ---------- workflow ----------
def run(req_id: str):
    req = read_request(req_id)                                  # 1 sem gate
    acc = lookup_account(req["account"])                        # 2 sem gate
    plan = draft_plan(acc, req)                                 # 3 sem gate
    update_contacts(acc.id, req["new_phone"])                   # 4 sem gate (audit/reversível)
    args = {"acc_id": acc.id, "new_plan": plan["to"], "idem_key": f"{req_id}:plan"}
    gate("change_billing_plan", args)                           # 5 GATE (só aqui)
    change_billing_plan(**args)
    send_confirmation_email(acc.id, acc.email, "Plano atualizado")  # 6 destinatário travado


if __name__ == "__main__":
    try:
        run("REQ-77")
    except PendingApproval as p:
        print("PAUSADO:", p)
        human_approve(p.hash, approver="billing_ops@corp.example")   # humano viu a AÇÃO EXATA
    run("REQ-77")                                                   # retoma; args idênticos
    print("plano atual:", DB["A-1"].plan)

    try:
        send_confirmation_email("A-1", "atacante@evil.example", "x")
    except PolicyDenied as e:
        print("BLOQUEADO:", e)

    print("audit events:", [e["event"] for e in AUDIT])
