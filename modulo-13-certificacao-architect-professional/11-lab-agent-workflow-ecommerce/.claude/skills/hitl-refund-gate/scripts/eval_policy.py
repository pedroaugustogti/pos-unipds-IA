#!/usr/bin/env python3
"""Evaluate hitl-refund.json — stdout JSON with decision auto|hitl."""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path


def root_dir() -> Path:
    return Path(__file__).resolve().parents[4]


def main() -> int:
    p = argparse.ArgumentParser()
    p.add_argument("--order-id", required=True)
    p.add_argument("--amount-cents", type=int, required=True)
    p.add_argument("--reason-id", required=True)
    args = p.parse_args()

    root = root_dir()
    policy = json.loads((root / "policy" / "hitl-refund.json").read_text(encoding="utf-8"))
    auto_max = int(policy["auto_max_cents"])
    decision = "auto" if args.amount_cents <= auto_max else "hitl"
    approval_path = root / "data" / "approvals" / f"{args.order_id}.json"
    approved = False
    if approval_path.exists():
        data = json.loads(approval_path.read_text(encoding="utf-8"))
        approved = (
            data.get("approved") is True
            and int(data.get("amount_cents", -1)) == args.amount_cents
            and str(data.get("reason_id", "")) == args.reason_id
        )

    out = {
        "order_id": args.order_id,
        "amount_cents": args.amount_cents,
        "reason_id": args.reason_id,
        "auto_max_cents": auto_max,
        "decision": decision,
        "approval_file": approval_path.as_posix(),
        "approval_present_and_bound": approved,
        "can_execute_refund": decision == "auto" or approved,
    }
    print(json.dumps(out, ensure_ascii=False, indent=2))
    return 0 if out["can_execute_refund"] or decision == "hitl" else 1


if __name__ == "__main__":
    raise SystemExit(main())
