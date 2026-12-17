#!/usr/bin/env python3
"""PostToolUse: roda o typecheck do sdk/ depois de editar um arquivo .ts em sdk/.

Exit 2 devolve o stderr ao Claude para que ele corrija a edição.
"""
from __future__ import annotations

import json
import os
import subprocess
import sys
from pathlib import Path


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

    if not (rel.startswith("sdk/") and rel.endswith(".ts")):
        return 0

    result = subprocess.run(
        ["npx", "tsc", "-p", "sdk/tsconfig.json", "--noEmit"],
        cwd=root,
        capture_output=True,
        text=True,
        timeout=180,
        shell=os.name == "nt",
    )
    if result.returncode != 0:
        sys.stderr.write(
            f"Typecheck do sdk/ falhou após editar {rel}.\n"
            f"{result.stdout or result.stderr}"
        )
        return 2
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
