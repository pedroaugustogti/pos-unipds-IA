#!/usr/bin/env python3
"""Hook PreToolUse (Bash): bloqueia comandos perigosos.

Contrato: JSON no stdin; exit 0 = permitir; exit 2 = bloquear (stderr volta ao modelo).
"""
import json
import re
import sys

BLOCK = [
    (r"\brm\s+-[a-z]*r[a-z]*f?\s+(/|~|\$HOME)", "rm -rf em raiz/home"),
    (r"\bcurl\b[^|]*\|\s*(sh|bash)", "pipe de rede para shell"),
    (r"\bgit\s+push\b.*(--force|-f\b)", "force push"),
    (r"\bgit\s+push\b.*\b(main|master)\b", "push direto na branch protegida"),
    (r"\.env\b|id_rsa|\.pem\b", "acesso a segredo"),
    (r"\bchmod\s+-R\s+777\b", "permissao ampla"),
]


def main() -> int:
    try:
        payload = json.load(sys.stdin)
    except json.JSONDecodeError:
        return 0  # nao quebra a sessao por entrada invalida
    if payload.get("tool_name") != "Bash":
        return 0
    cmd = (payload.get("tool_input") or {}).get("command", "")
    for pattern, reason in BLOCK:
        if re.search(pattern, cmd):
            print(f"BLOQUEADO pela politica Acme: {reason}. "
                  f"Peca aprovacao humana ou use alternativa segura.", file=sys.stderr)
            return 2
    return 0


if __name__ == "__main__":
    sys.exit(main())
