#!/usr/bin/env python3
"""PostToolUse after Edit|Write — non-blocking hint on stdout/stderr."""
from __future__ import annotations

import json
import sys


def main() -> int:
    try:
        payload = json.load(sys.stdin)
    except json.JSONDecodeError:
        return 0
    tool = payload.get("tool_name") or ""
    path = ""
    inp = payload.get("tool_input") or {}
    if isinstance(inp, dict):
        path = str(inp.get("file_path") or inp.get("path") or "")
    print(
        f"[post_edit] {tool} {path} — run pnpm lint / tests if billing touched",
        file=sys.stderr,
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
