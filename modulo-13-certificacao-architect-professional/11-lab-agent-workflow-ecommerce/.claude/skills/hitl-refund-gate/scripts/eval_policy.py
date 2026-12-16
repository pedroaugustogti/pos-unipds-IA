#!/usr/bin/env python3
"""Avalia o gate HITL de refund. Delegado à CLI única (mcp/scripts/refund-gate.mjs gate)."""
from __future__ import annotations

import argparse
import json
import subprocess
import sys
from pathlib import Path


def root_dir() -> Path:
    return Path(__file__).resolve().parents[4]


def main() -> int:
    p = argparse.ArgumentParser()
    p.add_argument("--order-id", required=True)
    p.add_argument("--amount-cents", type=int, required=True)
    p.add_argument("--reason-id", required=True)
    p.add_argument("--currency", default="BRL")
    p.add_argument("--refunded-before-cents", type=int, default=0)
    args = p.parse_args()

    root = root_dir()
    payload = json.dumps({
        "order_id": args.order_id,
        "amount_cents": args.amount_cents,
        "reason_id": args.reason_id,
        "currency": args.currency,
        "refunded_before_cents": args.refunded_before_cents,
    })
    proc = subprocess.run(
        ["node", str(root / "mcp" / "scripts" / "refund-gate.mjs"), "gate"],
        input=payload, capture_output=True, text=True, cwd=str(root), timeout=20,
    )
    try:
        out = json.loads(proc.stdout or "{}")
    except json.JSONDecodeError:
        out = {"canExecute": False, "reason": (proc.stderr or "gate sem saída").strip()}
    print(json.dumps(out, ensure_ascii=False, indent=2))
    return 0 if out.get("canExecute") else 1


if __name__ == "__main__":
    raise SystemExit(main())
