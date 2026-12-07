"""Triagem de causa raiz a partir de traces estruturados (D4 · 4.5).

    python trace_triage.py traces/*.json
Retorna a PRIMEIRA camada onde o fluxo diverge do esperado.
"""
from __future__ import annotations

import json
import sys
from pathlib import Path


def triage(t: dict) -> tuple[str, str]:
    gold = set(t.get("gold_fact_ids", []))
    retrieved = {c["fact_id"] for c in t.get("retrieved", [])}
    stale = [c for c in t.get("retrieved", []) if c.get("stale")]

    # 1) retrieval: o fato correto nunca chegou ao contexto
    if gold and not (gold & retrieved):
        why = "chunks defasados" if stale else "fato ausente do top-k"
        return "retrieval", why

    # 2) tool / subagente: erro engolido ou brief incompleto
    for call in t.get("tool_calls", []):
        if call.get("status") == "error" and call.get("agent_continued"):
            return "tool_error_handling", f"{call['name']} falhou e o agente seguiu"
        if call.get("args_invalid"):
            return "tool_args", f"{call['name']} com args inválidos"
    if t.get("subagent_brief_missing"):
        return "subagent_brief", f"brief omitiu: {', '.join(t['subagent_brief_missing'])}"

    # 3) fato presente no contexto
    if t.get("answer_claims_unsupported"):
        return "hallucination", "afirmação sem suporte em nenhum chunk (fato estava disponível)"
    if gold and not t.get("answer_uses_gold", True):
        if t.get("fixed_by_higher_tier"):
            return "model_mismatch", "falha consistente; só passa em tier maior com mesmo prompt/contexto"
        return "prompt", "contexto correto presente e ignorado/contradito"

    return "unknown", "sem divergência detectável; ampliar instrumentação"


if __name__ == "__main__":
    for p in sys.argv[1:] or sorted(Path(__file__).parent.glob("traces/*.json")):
        trace = json.loads(Path(p).read_text(encoding="utf-8"))
        cause, why = triage(trace)
        print(f"{Path(p).name:34} -> {cause:20} | {why}")
