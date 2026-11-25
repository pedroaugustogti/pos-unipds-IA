#!/usr/bin/env python3
"""PreToolUse Bash — exit 2 blocks the tool call."""
from __future__ import annotations

import json
import sys

DENY = (
    "git push --force",
    "git push -f",
    "rm -rf /",
    "drop table",
    "mkfs.",
    "curl ",
    " | bash",
    " | sh",
)


def main() -> int:
    try:
        payload = json.load(sys.stdin)
    except json.JSONDecodeError:
        return 0
    inp = payload.get("tool_input") or payload.get("input") or {}
    cmd = str(inp.get("command", "")).lower()
    for bad in DENY:
        if bad in cmd:
            print(f"blocked by PreToolUse: matched `{bad}`", file=sys.stderr)
            return 2
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
