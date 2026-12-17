#!/usr/bin/env python3
"""PostToolUse: roda o teste de paridade da política após editar policy/** ou config/**.

Exit 2 devolve o stderr ao Claude para que ele corrija a edição.
Só age em Edit/Write de arquivos dentro de policy/ ou config/.
"""
from __future__ import annotations

import json
import os
import subprocess
import sys
from pathlib import Path

WATCHED_DIRS = ("policy", "config")
PARITY_TEST = "mcp/test/unit/refund-policy.test.mjs"


def main() -> int:
    try:
        payload = json.load(sys.stdin)
    except json.JSONDecodeError:
        return 0

    if payload.get("tool_name") not in ("Edit", "Write", "MultiEdit"):
        return 0

    root = Path(os.environ.get("CLAUDE_PROJECT_DIR", Path.cwd())).resolve()
    raw_path = (payload.get("tool_input") or {}).get("file_path", "")
    if not raw_path:
        return 0

    try:
        rel = Path(raw_path).resolve().relative_to(root).as_posix()
    except ValueError:
        return 0

    if rel.split("/", 1)[0] not in WATCHED_DIRS:
        return 0

    result = subprocess.run(
        ["node", PARITY_TEST],
        cwd=root,
        capture_output=True,
        text=True,
        timeout=120,
    )
    if result.returncode != 0:
        sys.stderr.write(
            f"Teste de paridade da política falhou após editar {rel}.\n"
            f"Corrija YAML, JSON e gate antes de seguir.\n{result.stderr or result.stdout}"
        )
        return 2
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
