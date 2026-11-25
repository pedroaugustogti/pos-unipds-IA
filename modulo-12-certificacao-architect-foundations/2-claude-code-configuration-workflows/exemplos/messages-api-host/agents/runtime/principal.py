"""Session principal (JWT-like). Set by host before the agent loop."""

from __future__ import annotations

from contextvars import ContextVar

from agents.policy.roles import Principal

# Default demo actor: L2 can attempt refund; amount still hits refund policy HITL
_DEFAULT = Principal(
    sub="agent:support-bot",
    role="support_l2",
    customer_verified=True,
)

_current: ContextVar[Principal] = ContextVar("principal", default=_DEFAULT)


def get_principal() -> Principal:
    return _current.get()


def set_principal(principal: Principal) -> None:
    _current.set(principal)


def use_role(role: str, *, sub: str | None = None, customer_verified: bool = True) -> Principal:
    p = Principal(
        sub=sub or f"agent:{role}",
        role=role,
        customer_verified=customer_verified,
    )
    set_principal(p)
    return p
