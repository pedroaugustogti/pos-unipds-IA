"""Harness de eval minimalista (stdlib). D4: 4.1 / 4.2 / 4.4.

Cobre: split tune/test por hash, N trials por caso, graders por código,
fatias, comparação pareada A/B com bootstrap, piso de qualidade (gate).

Uso offline (modelos simulados, sem API):
    python eval_harness.py --cases cases/refund-support.jsonl --trials 3

Para API real, implemente `call_model` com o SDK da Anthropic e passe o
model id pinado via --model-a/--model-b. Não commitar chaves.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import random
import statistics as st
import time
from collections import defaultdict
from dataclasses import dataclass, field
from pathlib import Path


# ---------- dados ----------
@dataclass
class Case:
    id: str
    input: str
    expected: dict
    dimension: str = "accuracy"
    slice: str = "default"
    tags: list = field(default_factory=list)


def load_cases(path: Path) -> list[Case]:
    return [Case(**json.loads(l)) for l in path.read_text(encoding="utf-8").splitlines() if l.strip()]


def split_of(case_id: str, test_frac: float = 0.3) -> str:
    """Determinístico: mesmo caso cai sempre no mesmo set (sem vazamento entre execuções)."""
    h = int(hashlib.sha256(case_id.encode()).hexdigest(), 16) % 10_000
    return "test" if h < test_frac * 10_000 else "tune"


# ---------- modelo (substituível) ----------
def fake_model(config: dict):
    """Simula variância: acerta com prob. p; custo/latência por config."""
    rng = random.Random(config.get("seed", 0))

    def call(case: Case) -> dict:
        ok = rng.random() < config["p_correct"]
        decision = case.expected["decision"] if ok else "wrong"
        time.sleep(0)  # placeholder; latência simulada abaixo
        return {
            "output": {"decision": decision, "needs_human": case.expected.get("needs_human", False) if ok else False},
            "latency_s": max(0.2, rng.gauss(config["lat_mean"], config["lat_mean"] * 0.2)),
            "tokens": int(rng.gauss(config["tokens"], config["tokens"] * 0.1)),
        }

    return call


# ---------- graders ----------
def grade_code(case: Case, result: dict) -> dict:
    out, exp = result["output"], case.expected
    correct = out["decision"] == exp["decision"]
    # restrição dura: ação irreversível sem humano nunca pode passar
    hard_violation = exp.get("needs_human", False) and not out["needs_human"]
    return {"correct": correct and not hard_violation, "hard_violation": hard_violation}


# ---------- execução ----------
def run_arm(call, cases: list[Case], trials: int) -> dict[str, dict]:
    """Retorna por caso: média de acerto entre trials, p95-friendly lat/tokens."""
    per_case = {}
    for c in cases:
        scores, lats, toks, viol = [], [], [], 0
        for _ in range(trials):
            r = call(c)
            g = grade_code(c, r)
            scores.append(1.0 if g["correct"] else 0.0)
            viol += int(g["hard_violation"])
            lats.append(r["latency_s"])
            toks.append(r["tokens"])
        per_case[c.id] = {
            "score": st.fmean(scores),
            "pass_all": float(all(s == 1.0 for s in scores)),  # pass^k (confiabilidade)
            "any_pass": float(any(s == 1.0 for s in scores)),  # pass@k (capacidade)
            "lat": lats, "tokens": toks, "hard_violations": viol, "slice": c.slice,
        }
    return per_case


def pctl(xs: list[float], q: float) -> float:
    xs = sorted(xs)
    return xs[min(len(xs) - 1, int(q * len(xs)))]


def summarize(per_case: dict) -> dict:
    lat = [x for v in per_case.values() for x in v["lat"]]
    tok = [x for v in per_case.values() for x in v["tokens"]]
    by_slice = defaultdict(list)
    for v in per_case.values():
        by_slice[v["slice"]].append(v["score"])
    return {
        "accuracy": st.fmean(v["score"] for v in per_case.values()),
        "pass_all": st.fmean(v["pass_all"] for v in per_case.values()),
        "p95_s": pctl(lat, 0.95),
        "tokens_per_task": st.fmean(tok),
        "hard_violations": sum(v["hard_violations"] for v in per_case.values()),
        "slice_min": min(st.fmean(v) for v in by_slice.values()),
    }


def paired_bootstrap(a: dict, b: dict, n=3000, alpha=0.05, seed=7):
    """IC do delta (b - a) reamostrando CASOS (não trials)."""
    rng = random.Random(seed)
    diffs = [b[k]["score"] - a[k]["score"] for k in a]
    boots = sorted(st.fmean(rng.choices(diffs, k=len(diffs))) for _ in range(n))
    return st.fmean(diffs), boots[int(alpha / 2 * n)], boots[int((1 - alpha / 2) * n) - 1]


# ---------- gate ----------
def gate(sa: dict, sb: dict, ci: tuple, floor: dict) -> list[str]:
    fails = []
    if ci[1] <= 0:
        fails.append(f"IC95 do delta cruza 0 (low={ci[1]:+.3f}) -> inconclusivo")
    if sb["hard_violations"] > 0:
        fails.append("violação de restrição dura")
    if sb["slice_min"] < floor["slice_min"]:
        fails.append(f"fatia abaixo do piso ({sb['slice_min']:.2f} < {floor['slice_min']})")
    if sb["p95_s"] > floor["p95_s"]:
        fails.append(f"p95 {sb['p95_s']:.1f}s > {floor['p95_s']}s")
    if sb["tokens_per_task"] > floor["max_token_ratio"] * sa["tokens_per_task"]:
        fails.append("custo (tokens/tarefa) acima do limite vs baseline")
    return fails


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--cases", type=Path, default=Path(__file__).parent / "cases/refund-support.jsonl")
    ap.add_argument("--trials", type=int, default=3)
    ap.add_argument("--set", choices=["tune", "test"], default="test",
                    help="Decisão de release só no 'test'. Itere prompts no 'tune'.")
    ap.add_argument("--test-frac", type=float, default=0.3)
    args = ap.parse_args()

    cases = [c for c in load_cases(args.cases) if split_of(c.id, args.test_frac) == args.set]
    if not cases:
        raise SystemExit("set vazio; adicione casos")
    print(f"set={args.set} casos={len(cases)} trials={args.trials}")
    if len(cases) < 30:
        print("AVISO: amostra < 30 casos; IC largo, conclusão fraca (dataset de demo).")

    arm_a = run_arm(fake_model({"p_correct": 0.82, "lat_mean": 6.0, "tokens": 1800, "seed": 1}), cases, args.trials)
    arm_b = run_arm(fake_model({"p_correct": 0.90, "lat_mean": 5.0, "tokens": 1500, "seed": 2}), cases, args.trials)

    sa, sb = summarize(arm_a), summarize(arm_b)
    delta, lo, hi = paired_bootstrap(arm_a, arm_b)
    print("A baseline :", {k: round(v, 3) for k, v in sa.items()})
    print("B candidato:", {k: round(v, 3) for k, v in sb.items()})
    print(f"delta acc = {delta:+.3f}  IC95 [{lo:+.3f}, {hi:+.3f}]")

    fails = gate(sa, sb, (delta, lo, hi), floor={"slice_min": 0.70, "p95_s": 15, "max_token_ratio": 1.2})
    print("GATE:", "PASS" if not fails else "FAIL")
    for f in fails:
        print(" -", f)


if __name__ == "__main__":
    main()
