"""Caso real: roles × refund — RBAC depois policy.

  py -3 agents/runtime/demo_rbac_refund.py
"""

from __future__ import annotations

import json
import sys
from pathlib import Path

_ROOT = Path(__file__).resolve().parents[2]
if str(_ROOT) not in sys.path:
    sys.path.insert(0, str(_ROOT))

from agents.policy.roles import Principal, tools_for_role  # noqa: E402
from agents.runtime.hooks import pre_tool_use  # noqa: E402
from agents.runtime.principal import set_principal  # noqa: E402


CASES = [
    {
        "title": "L1 tenta process_refund $50 — RBAC deny",
        "principal": Principal("u:l1", "support_l1"),
        "tool": "process_refund",
        "input": {"order_id": "ORD-88421", "amount": 50.0, "currency": "USD"},
    },
    {
        "title": "L2 process_refund $50 — RBAC ok + policy auto_allow",
        "principal": Principal("u:l2", "support_l2"),
        "tool": "process_refund",
        "input": {"order_id": "ORD-88421", "amount": 50.0, "currency": "USD"},
    },
    {
        "title": "L2 process_refund $129 — RBAC ok + policy HITL redirect",
        "principal": Principal("u:l2", "support_l2"),
        "tool": "process_refund",
        "input": {"order_id": "ORD-88421", "amount": 129.0, "currency": "USD"},
    },
    {
        "title": "readonly_bot process_refund $20 — RBAC deny",
        "principal": Principal("bot:ro", "readonly_bot"),
        "tool": "process_refund",
        "input": {"order_id": "ORD-88421", "amount": 20.0, "currency": "USD"},
    },
    {
        "title": "L1 escalate_to_human — RBAC ok (sem create)",
        "principal": Principal("u:l1", "support_l1"),
        "tool": "escalate_to_human",
        "input": {"reason": "customer asks human for damaged item"},
    },
]


def main() -> None:
    for case in CASES:
        set_principal(case["principal"])
        role = case["principal"].role
        print(f"\n=== {case['title']} ===")
        print(f"role={role} tools_hotset={tools_for_role(role)}")
        d = pre_tool_use(case["tool"], case["input"])
        print(
            json.dumps(
                {
                    "allow": d.allow,
                    "redirect": d.redirect_tool,
                    "reason": d.reason,
                },
                ensure_ascii=False,
                indent=2,
            )
        )


if __name__ == "__main__":
    main()
