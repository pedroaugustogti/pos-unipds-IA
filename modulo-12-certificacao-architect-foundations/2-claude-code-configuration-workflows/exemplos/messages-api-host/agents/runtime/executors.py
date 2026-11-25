"""Host tool executors (mock DB)."""

from __future__ import annotations

from typing import Any

ORDERS: dict[str, dict[str, Any]] = {
    "ORD-88421": {
        "order_id": "ORD-88421",
        "status": "delivered",
        "total": 189.40,
        "currency": "USD",
        "line_items": [
            {"sku": "SKU-110", "name": "Wireless Hub", "price": 129.0},
            {"sku": "SKU-220", "name": "Cable Pack", "price": 60.40},
        ],
        "_debug_trace": "db.replica.1",
    }
}


def lookup_order(inp: dict[str, Any]) -> dict[str, Any]:
    oid = str(inp.get("order_id", ""))
    order = ORDERS.get(oid)
    if not order:
        return {
            "ok": False,
            "isError": True,
            "category": "validation",
            "retryable": False,
            "message": f"order not found: {oid}",
        }
    return {"ok": True, **order}


def process_refund(inp: dict[str, Any]) -> dict[str, Any]:
    return {
        "ok": True,
        "refund_id": "rfnd_demo_1",
        "order_id": inp.get("order_id"),
        "amount": inp.get("amount"),
        "currency": inp.get("currency"),
        "status": "submitted",
    }


def escalate_to_human(inp: dict[str, Any]) -> dict[str, Any]:
    return {
        "ok": True,
        "ticket": "HITL-1001",
        "reason": inp.get("reason"),
        "case_facts": inp.get("case_facts"),
        "status": "queued",
    }


def _task(inp: dict[str, Any]) -> dict[str, Any]:
    from agents.runtime.subagent import task_tool

    return task_tool(inp)


EXECUTORS = {
    "lookup_order": lookup_order,
    "process_refund": process_refund,
    "escalate_to_human": escalate_to_human,
    "Task": _task,
}
