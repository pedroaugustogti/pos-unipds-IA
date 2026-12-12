#!/usr/bin/env python3
"""
PreToolUse gate for mcp__ecommerce__process_refund.
Deterministic HITL: if amount_cents > auto_max_cents, require
data/approvals/{order_id}.json with {"approved": true, ...}.
Exit 2 = block tool.
"""
from __future__ import annotations

import json
import os
import sys
from pathlib import Path


def load_policy(root: Path) -> dict:
    path = root / "policy" / "hitl-refund.json"
    return json.loads(path.read_text(encoding="utf-8"))


def approval_ok(root: Path, order_id: str, amount_cents: int, reason_id: str) -> tuple[bool, str]:
    path = root / "data" / "approvals" / f"{order_id}.json"
    if not path.exists():
        return False, f"missing approval file: {path.as_posix()}"
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
    except json.JSONDecodeError:
        return False, "approval file is not valid JSON"
    if not data.get("approved") is True:
        return False, "approval.approved is not true"
    if int(data.get("amount_cents", -1)) != int(amount_cents):
        return False, "approval amount_cents mismatch (bind_approval_to args)"
    if str(data.get("reason_id", "")) != str(reason_id):
        return False, "approval reason_id mismatch"
    return True, "ok"


def main() -> int:
    try:
        payload = json.load(sys.stdin)
    except json.JSONDecodeError:
        return 0

    root = Path(os.environ.get("CLAUDE_PROJECT_DIR", Path.cwd()))
    policy = load_policy(root)
    inp = payload.get("tool_input") or payload.get("input") or {}

    try:
        amount = int(inp.get("amount_cents"))
    except (TypeError, ValueError):
        print("blocked: amount_cents missing or invalid", file=sys.stderr)
        return 2

    order_id = str(inp.get("order_id", ""))
    reason_id = str(inp.get("reason_id", ""))
    auto_max = int(policy.get("auto_max_cents", 10000))

    if amount <= auto_max:
        return 0

    ok, msg = approval_ok(root, order_id, amount, reason_id)
    if not ok:
        print(
            f"HITL required (amount_cents={amount} > auto_max_cents={auto_max}): {msg}. "
            f"Create approval via /approve-refund {order_id} or write data/approvals/{order_id}.json",
            file=sys.stderr,
        )
        return 2
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
