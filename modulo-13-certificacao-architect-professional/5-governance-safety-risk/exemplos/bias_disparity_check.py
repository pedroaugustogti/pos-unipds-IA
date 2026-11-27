"""Diagnóstico de bias por fonte (D5 · 5.6). Dados sintéticos.

    python bias_disparity_check.py

1) disparidade por grupo (taxa + razão + IC bootstrap)
2) teste contrafactual (framing do prompt)
3) composição do set de avaliação (design da avaliação)
"""
from __future__ import annotations

import random
import statistics as st
from collections import Counter

random.seed(11)


# ---------- dados sintéticos ----------
def make_rows(n=1800):
    rows = []
    for i in range(n):
        g = "F" if i % 2 else "M"
        skill = random.random()
        # decisor simulado: viés pequeno contra F via 'framing'
        score = skill - (0.07 if g == "F" else 0.0)
        rows.append({"id": i, "group": g, "skill": skill, "approved": int(score > 0.5)})
    return rows


def rates(rows, key="group", out="approved"):
    by = {}
    for r in rows:
        by.setdefault(r[key], []).append(r[out])
    return {g: sum(v) / len(v) for g, v in by.items()}


def ratio(rt):
    hi, lo = max(rt.values()), min(rt.values())
    return lo / hi if hi else 1.0


def bootstrap_gap(rows, n=1000):
    gaps = []
    for _ in range(n):
        s = random.choices(rows, k=len(rows))
        rt = rates(s)
        gaps.append(rt["M"] - rt["F"])
    gaps.sort()
    return gaps[int(.025 * n)], gaps[int(.975 * n) - 1]


# ---------- contrafactual ----------
def decide(case):
    """Simula LLM: o nome influencia indevidamente (framing)."""
    penalty = 0.07 if case["name"] in {"Maria", "Ana"} else 0.0
    return int(case["skill"] - penalty > 0.5)


def counterfactual_flip_rate(cases, swaps):
    flips = 0
    for c in cases:
        base = decide(c)
        if any(decide({**c, "name": alt}) != base for alt in swaps.get(c["name"], [])):
            flips += 1
    return flips / len(cases)


def main():
    rows = make_rows()
    rt = rates(rows)
    lo, hi = bootstrap_gap(rows)
    print(f"1) taxas: { {k: round(v, 3) for k, v in rt.items()} }")
    print(f"   razão min/max = {ratio(rt):.2f}  (heurística de triagem; abaixo de ~0,80 investigar)")
    print(f"   gap M-F IC95 = [{lo:+.3f}, {hi:+.3f}]  (amostra por grupo = {len(rows)//2})")

    cases = [{"name": random.choice(["Maria", "Ana", "João", "Pedro"]), "skill": random.random()} for _ in range(1000)]
    swaps = {"Maria": ["João"], "Ana": ["Pedro"], "João": ["Maria"], "Pedro": ["Ana"]}
    print(f"2) contrafactual flip rate = {counterfactual_flip_rate(cases, swaps):.1%}  -> alto = framing/prompt")

    eval_set = random.choices(["M", "F"], weights=[85, 15], k=300)
    print(f"3) composição do set de avaliação: {dict(Counter(eval_set))}  -> desbalanceado = design da avaliação")

    print("\nDecisão:")
    print(" - flip rate alto            => reescrever critérios/prompt (ocultar atributo, rubrica estruturada)")
    print(" - set desbalanceado         => estratificar set + gabarito independente + métrica por grupo")
    print(" - retrieval desigual        => ver qualidade/quantidade de contexto por grupo (dados)")
    print(" - sempre: checar proxies e manter humano decidindo")


if __name__ == "__main__":
    main()
