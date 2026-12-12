#!/usr/bin/env python3
"""Append hook events to data/audit/hooks.jsonl (best-effort)."""
from __future__ import annotations

import json
import os
import sys
from datetime import datetime, timezone
from pathlib import Path


def main() -> int:
    try:
        payload = json.load(sys.stdin)
    except json.JSONDecodeError:
        payload = {}

    root = Path(os.environ.get("CLAUDE_PROJECT_DIR", Path.cwd()))
    out = root / "data" / "audit" / "hooks.jsonl"
    out.parent.mkdir(parents=True, exist_ok=True)
    row = {
        "ts": datetime.now(timezone.utc).isoformat(),
        "event": payload.get("hook_event_name") or payload.get("event"),
        "tool": payload.get("tool_name"),
        "matcher": payload.get("matcher"),
    }
    with out.open("a", encoding="utf-8") as f:
        f.write(json.dumps(row, ensure_ascii=False) + "\n")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
