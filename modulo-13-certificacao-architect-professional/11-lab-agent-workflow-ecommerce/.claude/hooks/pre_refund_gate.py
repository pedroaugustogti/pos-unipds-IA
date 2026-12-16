#!/usr/bin/env python3
"""
PreToolUse gate para mcp__ecommerce__process_refund (Claude Code CLI).

Não duplica a regra: chama a mesma decisão do servidor MCP (mcp/scripts/refund-gate.mjs).
Falha fechada: se o gate não rodar ou não responder, o refund é bloqueado (exit 2).
O hook não lê o banco, então refunded_before_cents = 0 (limite inferior). O servidor MCP
recalcula o saldo real e é a barreira final.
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
        print("refund blocked: hook recebeu payload inválido", file=sys.stderr)
        return 2

    root = Path(os.environ.get("CLAUDE_PROJECT_DIR", Path.cwd()))
    inp = payload.get("tool_input") or payload.get("input") or {}
    gate_input = {
        "order_id": str(inp.get("order_id", "")),
        "amount_cents": inp.get("amount_cents"),
        "reason_id": str(inp.get("reason_id", "")),
        "currency": str(inp.get("currency", "BRL")),
    }
    try:
        proc = subprocess.run(
            ["node", str(root / "mcp" / "scripts" / "refund-gate.mjs"), "gate"],
            input=json.dumps(gate_input),
            capture_output=True,
            text=True,
            timeout=20,
            cwd=str(root),
        )
    except (OSError, subprocess.SubprocessError) as exc:
        print(f"refund blocked: gate indisponível ({exc})", file=sys.stderr)
        return 2

    if proc.returncode != 0:
        detail = (proc.stdout or proc.stderr or "").strip()
        print(f"HITL required: {detail}. Aprovação: node mcp/scripts/refund-gate.mjs approve ...", file=sys.stderr)
        return 2
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
