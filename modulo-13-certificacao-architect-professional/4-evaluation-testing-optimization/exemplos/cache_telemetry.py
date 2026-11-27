"""Telemetria de cache + gate de qualidade (D4 · 4.6).

    python cache_telemetry.py

Entrada: lista de `usage` (campos do response da API Messages).
Saída: cache hit rate, tokens por tarefa, diagnóstico e gate de piso de qualidade.
"""
from __future__ import annotations

from dataclasses import dataclass


@dataclass
class Usage:
    input_tokens: int
    output_tokens: int
    cache_creation_input_tokens: int = 0
    cache_read_input_tokens: int = 0


def hit_rate(us: list[Usage]) -> float:
    read = sum(u.cache_read_input_tokens for u in us)
    total = read + sum(u.cache_creation_input_tokens + u.input_tokens for u in us)
    return read / total if total else 0.0


def diagnose(us: list[Usage]) -> str:
    hr = hit_rate(us)
    writes = sum(u.cache_creation_input_tokens for u in us)
    reads = sum(u.cache_read_input_tokens for u in us)
    if writes == 0 and reads == 0:
        return "cache nunca grava: prefixo abaixo do mínimo cacheável ou cache_control ausente"
    if hr < 0.3 and writes > 0:
        return "escrita em toda chamada, leitura ~0: prefixo instável (timestamp/ID/ordem de tools) ou TTL expirando"
    if hr < 0.7:
        return "hit parcial: verificar variação de prefixo por tenant/segmento e intervalo entre requests vs TTL"
    return "ok"


def quality_gate(baseline: dict, candidate: dict, floor_pp: float = 1.0, max_over_refusal: float = 0.03) -> list[str]:
    """Otimização só vira release se qualidade ficar acima do piso."""
    fails = []
    if candidate["quality"] < baseline["quality"] - floor_pp / 100:
        fails.append(f"qualidade {candidate['quality']:.3f} < baseline-{floor_pp}pp")
    if candidate["over_refusal"] > max_over_refusal:
        fails.append("over-refusal acima do limite")
    if candidate["slice_min"] < baseline["slice_min"] - 0.02:
        fails.append("fatia crítica regrediu")
    return fails


if __name__ == "__main__":
    # Antes: prefixo com timestamp no início -> sempre miss
    before = [Usage(input_tokens=200, output_tokens=300, cache_creation_input_tokens=9000) for _ in range(50)]
    # Depois: bloco estático primeiro; dinâmico após o breakpoint
    after = [Usage(input_tokens=250, output_tokens=300, cache_read_input_tokens=9000) for _ in range(50)]
    after[0] = Usage(input_tokens=250, output_tokens=300, cache_creation_input_tokens=9000)

    for name, us in (("antes", before), ("depois", after)):
        print(f"{name:7} hit_rate={hit_rate(us):.2%}  diag={diagnose(us)}")

    base = {"quality": 0.842, "over_refusal": 0.021, "slice_min": 0.78}
    cand = {"quality": 0.838, "over_refusal": 0.022, "slice_min": 0.77}
    fails = quality_gate(base, cand)
    print("GATE qualidade:", "PASS" if not fails else f"FAIL {fails}")
