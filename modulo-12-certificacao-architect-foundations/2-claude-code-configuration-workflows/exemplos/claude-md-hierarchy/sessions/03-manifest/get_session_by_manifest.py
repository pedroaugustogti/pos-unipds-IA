"""CCAR-F 5.4 — resolve session id/name from export manifest."""

from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path


def load_manifest(path: Path) -> dict:
    data = json.loads(path.read_text(encoding="utf-8"))
    if "session" not in data or "id" not in data["session"]:
        raise SystemExit(f"manifest missing session.id: {path}")
    return data


def main() -> int:
    p = argparse.ArgumentParser(description="Get Claude session ref from manifest.json")
    p.add_argument("manifest", type=Path, help="Path to manifest.json")
    p.add_argument(
        "--print",
        choices=("id", "name", "resume-cmd", "json"),
        default="resume-cmd",
        help="What to print (default: resume-cmd)",
    )
    args = p.parse_args()

    m = load_manifest(args.manifest)
    sid = m["session"]["id"]
    name = m["session"].get("name") or sid
    export_dir = args.manifest.parent
    case_facts = export_dir / m.get("artifacts", {}).get("case_facts", "case-facts.md")

    if args.print == "id":
        print(sid)
    elif args.print == "name":
        print(name)
    elif args.print == "json":
        print(
            json.dumps(
                {
                    "session_id": sid,
                    "session_name": name,
                    "phase": m.get("recovery", {}).get("phase"),
                    "case_facts": str(case_facts) if case_facts.exists() else None,
                },
                indent=2,
            )
        )
    else:
        # Prefer name for humans; id always works with --resume
        print(f'claude --resume {sid}')
        if case_facts.exists():
            print(f"# reinject: {case_facts}", file=sys.stderr)

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
