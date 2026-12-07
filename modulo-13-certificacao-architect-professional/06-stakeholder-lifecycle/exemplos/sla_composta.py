"""Disponibilidade composta de uma cadeia serial de dependências (skill 6.1)."""
from math import prod

CADEIA = {
    "api-modelo": 0.999,
    "retrieval": 0.999,
    "tool-crm": 0.995,
    "gateway": 0.9995,
}


def serial(avail: dict[str, float]) -> float:
    return prod(avail.values())


def com_fallback(primario: float, fallback: float) -> float:
    """Paralelo: falha só se ambos falharem (assume independência — otimista)."""
    return 1 - (1 - primario) * (1 - fallback)


def downtime_min_mes(a: float, dias: int = 30) -> float:
    return (1 - a) * dias * 24 * 60


if __name__ == "__main__":
    a = serial(CADEIA)
    print(f"serial        : {a:.4%}  (~{downtime_min_mes(a):.0f} min/mes fora)")
    alvo = 0.9999
    print(f"alvo 99,99%   : viavel? {a >= alvo}")

    # degradado: sem tool-crm, o fluxo continua em modo consulta
    degradada = {k: v for k, v in CADEIA.items() if k != "tool-crm"}
    ad = serial(degradada)
    print(f"modo degradado: {ad:.4%} (sem tool-crm)")

    # fallback de modelo (outro tier/regiao)
    cadeia_fb = dict(CADEIA)
    cadeia_fb["api-modelo"] = com_fallback(0.999, 0.998)
    print(f"c/ fallback   : {serial(cadeia_fb):.4%}")
