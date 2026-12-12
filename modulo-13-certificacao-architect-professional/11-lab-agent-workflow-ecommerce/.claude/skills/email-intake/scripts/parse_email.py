#!/usr/bin/env python3
"""Deterministic .eml parser for the lab (stdout = JSON)."""
from __future__ import annotations

import json
import re
import sys
from email import policy
from email.parser import BytesParser
from pathlib import Path


def classify(subject: str, body: str) -> str:
    text = f"{subject}\n{body}".lower()
    if any(w in text for w in ("reembolso", "refund", "cancelamento", "cancelar")):
        return "refund"
    if any(w in text for w in ("pagamento", "payment", "cartão", "cartao", "recusado")):
        return "payment_status"
    return "other"


def main() -> int:
    if len(sys.argv) < 2:
        print(json.dumps({"error": "usage: parse_email.py <path.eml>"}))
        return 1
    path = Path(sys.argv[1])
    raw = path.read_bytes()
    msg = BytesParser(policy=policy.default).parsebytes(raw)
    body = msg.get_body(preferencelist=("plain", "html"))
    text = body.get_content() if body else ""
    subject = str(msg.get("subject", ""))
    frm = str(msg.get("from", ""))
    order = None
    m = re.search(r"ORD-\d+", subject + "\n" + text, re.I)
    if m:
        order = m.group(0).upper()
    cus = None
    m2 = re.search(r"CUS-\d+", subject + "\n" + text, re.I)
    if m2:
        cus = m2.group(0).upper()
    out = {
        "path": path.as_posix(),
        "from": frm,
        "subject": subject,
        "order_id": order,
        "customer_id": cus,
        "intent": classify(subject, text),
        "preview": text.strip()[:280],
    }
    print(json.dumps(out, ensure_ascii=False, indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
