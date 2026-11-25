#!/usr/bin/env python3
"""Validate CI Claude JSON; exit 1 on blocker/high findings."""
from __future__ import annotations

import json
import sys
from pathlib import Path

REQUIRED = {
    "file",
    "line",
    "severity",
    "category",
    "rule_id",
    "message",
    "confidence",
}
FAIL_SEVERITIES = {"blocker", "high"}


def main() -> int:
    if len(sys.argv) < 2:
        print("usage: gate_reviews.py <review.json>...", file=sys.stderr)
        return 2

    fail = False
    for path in sys.argv[1:]:
        data = json.loads(Path(path).read_text(encoding="utf-8"))
        findings = data.get("findings")
        if not isinstance(findings, list):
            print(f"{path}: missing findings[]", file=sys.stderr)
            fail = True
            continue
        for i, item in enumerate(findings):
            missing = REQUIRED - set(item)
            if missing:
                print(f"{path}[{i}]: missing {sorted(missing)}", file=sys.stderr)
                fail = True
            if item.get("severity") in FAIL_SEVERITIES:
                print(
                    f"{path}[{i}]: {item.get('severity')} "
                    f"{item.get('file')}:{item.get('line')} {item.get('message')}",
                    file=sys.stderr,
                )
                fail = True
    return 1 if fail else 0


if __name__ == "__main__":
    raise SystemExit(main())
