#!/usr/bin/env python3
"""PostToolUse — append ecommerce tool results to data/audit/post-tool.jsonl."""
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
        return 0

    root = Path(os.environ.get("CLAUDE_PROJECT_DIR", Path.cwd()))
    out = root / "data" / "audit" / "post-tool.jsonl"
    out.parent.mkdir(parents=True, exist_ok=True)
    row = {
        "ts": datetime.now(timezone.utc).isoformat(),
        "tool": payload.get("tool_name"),
        "input": payload.get("tool_input") or payload.get("input"),
        "has_response": "tool_response" in payload or "response" in payload,
    }
    with out.open("a", encoding="utf-8") as f:
        f.write(json.dumps(row, ensure_ascii=False) + "\n")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
