"""Valida manifesto de handoff: todo alerta/premissa precisa de runbook e dono (skill 6.3)."""
import sys
import yaml  # pip install pyyaml

REQUIRED_TOP = ["service", "owner", "on_call", "model", "assumptions",
                "dependencies", "alerts", "kill_switch", "evals"]


def lint(doc: dict) -> list[str]:
    errs = [f"campo ausente: {k}" for k in REQUIRED_TOP if k not in doc]
    for a in doc.get("assumptions", []):
        if not a.get("signal"):
            errs.append(f"premissa {a.get('id')} sem sinal de violacao")
        if not a.get("runbook"):
            errs.append(f"premissa {a.get('id')} sem runbook")
    for d in doc.get("dependencies", []):
        for k in ("owner", "sla", "fallback"):
            if not d.get(k):
                errs.append(f"dependencia {d.get('name')} sem {k}")
    for al in doc.get("alerts", []):
        for k in ("threshold", "runbook", "owner"):
            if not al.get(k):
                errs.append(f"alerta {al.get('name')} sem {k}")
    if not doc.get("model", {}).get("deprecation_review"):
        errs.append("modelo sem data de revisao de depreciacao")
    return errs


if __name__ == "__main__":
    with open(sys.argv[1], encoding="utf-8") as fh:
        problems = lint(yaml.safe_load(fh))
    for p in problems:
        print("FALHA:", p)
    sys.exit(1 if problems else 0)
