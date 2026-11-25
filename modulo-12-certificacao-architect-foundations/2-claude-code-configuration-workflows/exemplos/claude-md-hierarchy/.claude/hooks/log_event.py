#!/usr/bin/env python3
"""Generic hook logger — exit 0 always (observe-only)."""
from __future__ import annotations

import json
import sys
from datetime import datetime, timezone
from pathlib import Path


def main() -> int:
    try:
        payload = json.load(sys.stdin)
    except json.JSONDecodeError:
        payload = {}
    log = Path(__file__).resolve().parent / "_hook_events.jsonl"
    row = {
        "ts": datetime.now(timezone.utc).isoformat(),
        "event": payload.get("hook_event_name") or payload.get("event") or "unknown",
        "keys": sorted(payload.keys())[:20],
    }
    with log.open("a", encoding="utf-8") as f:
        f.write(json.dumps(row, ensure_ascii=False) + "\n")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
