"""Refund policy (regra de negócio). Gate em runtime/hooks.py consulta isto."""

from __future__ import annotations

from dataclasses import dataclass
from enum import Enum
from typing import Any


class RefundVerdict(str, Enum):
    AUTO_ALLOW = "auto_allow"
    REQUIRE_HITL = "require_hitl"
    DENY_TIER2 = "deny_agent_escalate_tier2"
    BLOCK = "block"


@dataclass(frozen=True)
class RefundPolicy:
    auto_allow_max: float = 100.0
    hitl_max: float = 500.0
    require_customer_verified: bool = True
    escalate_requires_reason: bool = True
    currency: str = "USD"


# Espelho de refund_v3.yaml (lab sem PyYAML)
REFUND_POLICY = RefundPolicy()


@dataclass
class PolicyDecision:
    verdict: RefundVerdict
    reason: str


def evaluate_refund(
    amount: float,
    *,
    case: dict[str, Any] | None = None,
    currency: str | None = None,
    policy: RefundPolicy = REFUND_POLICY,
) -> PolicyDecision:
    case = case or {}
    cur = (currency or case.get("currency") or policy.currency).upper()
    if cur != policy.currency:
        return PolicyDecision(
            RefundVerdict.BLOCK,
            f"currency {cur} != policy {policy.currency}",
        )
    if policy.require_customer_verified and not case.get("customer_verified"):
        return PolicyDecision(
            RefundVerdict.BLOCK,
            "customer not verified — verify identity before refund",
        )
    if amount <= policy.auto_allow_max:
        return PolicyDecision(
            RefundVerdict.AUTO_ALLOW,
            f"amount ${amount} <= auto limit ${policy.auto_allow_max}",
        )
    if amount <= policy.hitl_max:
        return PolicyDecision(
            RefundVerdict.REQUIRE_HITL,
            f"amount ${amount} > ${policy.auto_allow_max} and <= ${policy.hitl_max} → HITL",
        )
    return PolicyDecision(
        RefundVerdict.DENY_TIER2,
        f"amount ${amount} > ${policy.hitl_max} → tier-2 only (agent must not auto-refund)",
    )


def escalate_allowed(
    reason: str | None,
    *,
    policy: RefundPolicy = REFUND_POLICY,
) -> PolicyDecision:
    if policy.escalate_requires_reason and not (reason or "").strip():
        return PolicyDecision(RefundVerdict.BLOCK, "escalate requires reason")
    return PolicyDecision(RefundVerdict.AUTO_ALLOW, "escalate ok")
