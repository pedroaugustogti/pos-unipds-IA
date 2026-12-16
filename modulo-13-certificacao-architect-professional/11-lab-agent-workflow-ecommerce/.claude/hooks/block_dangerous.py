#!/usr/bin/env python3
"""PreToolUse Bash. Exit 2 bloqueia a chamada. Casa por regex com limite de palavra, não por substring."""
from __future__ import annotations

import json
import re
import sys

# Cada regra: (regex, motivo). Aplicadas ao comando em minúsculas.
DENY_RULES = [
    (re.compile(r"\bgit\s+push\b.*\s(--force|-f)(\s|$|-)"), "git push forçado"),
    (re.compile(r"\bgit\s+push\b.*--force-with-lease"), "git push forçado"),
    (re.compile(r"\brm\s+(-[a-z]*r[a-z]*f|-[a-z]*f[a-z]*r|--recursive\s+--force|--force\s+--recursive)\b"), "rm recursivo forçado"),
    (re.compile(r"\bsudo\b"), "sudo"),
    (re.compile(r"\b(curl|wget)\b[^|;&]*\|\s*(ba|z|da)?sh\b"), "download para shell"),
    (re.compile(r"\|\s*(ba|z|da)?sh\b"), "pipe para shell"),
    (re.compile(r"\bmkfs(\.\w+)?\b"), "formatação de disco"),
    (re.compile(r"\bdd\s+if=.*\bof=/dev/"), "escrita direta em dispositivo"),
    (re.compile(r">\s*data/approvals/"), "escrita em data/approvals via shell"),
    (re.compile(r"\bcp\b.*\bdata/approvals/"), "cópia para data/approvals via shell"),
    (re.compile(r"\bnode\s+mcp/scripts/refund-gate\.mjs\s+approve\b"), "aprovação HITL deve ser feita por humano, fora do agente"),
]


def main() -> int:
    try:
        payload = json.load(sys.stdin)
    except json.JSONDecodeError:
        return 0
    inp = payload.get("tool_input") or payload.get("input") or {}
    cmd = str(inp.get("command", "")).lower()
    for rx, reason in DENY_RULES:
        if rx.search(cmd):
            print(f"blocked by PreToolUse: {reason}", file=sys.stderr)
            return 2
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
