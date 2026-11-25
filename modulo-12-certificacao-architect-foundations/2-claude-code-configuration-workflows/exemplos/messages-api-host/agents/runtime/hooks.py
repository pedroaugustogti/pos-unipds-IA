"""Host PreToolUse / PostToolUse gate (API). CLI Bash hooks: .claude/hooks/.

Ordem do gate (prova 2.6):
  1) RBAC / permissions  → agents/policy/roles.py
  2) Refund policy       → agents/policy/refund.py
"""

from __future__ import annotations

from dataclasses import dataclass
from typing import Any

from agents.policy import (
    RefundVerdict,
    escalate_allowed,
    evaluate_refund,
)
from agents.policy.roles import can_invoke
from agents.runtime.principal import get_principal


@dataclass
class HookDecision:
    allow: bool
    input: dict[str, Any]
    reason: str = ""
    redirect_tool: str | None = None


def _case_from_input(inp: dict[str, Any]) -> dict[str, Any]:
    principal = get_principal()
    return {
        "customer_verified": bool(
            inp.get("customer_verified", principal.customer_verified)
        ),
        "currency": inp.get("currency") or "USD",
        "customer_id": inp.get("customer_id"),
        "order_id": inp.get("order_id"),
        "actor_sub": principal.sub,
        "actor_role": principal.role,
    }


def pre_tool_use(name: str, tool_input: dict[str, Any]) -> HookDecision:
    """Gate: RBAC first, then business policy."""
    inp = dict(tool_input)
    principal = get_principal()

    # --- 1) Roles & permissions (business auth) ---
    authz = can_invoke(name, principal)
    if not authz.allow:
        return HookDecision(
            allow=False,
            input=inp,
            reason=f"RBAC deny: {authz.reason}",
        )

    # --- 2) Refund amount policy ---
    if name == "process_refund":
        amount = float(inp.get("amount") or 0)
        decision = evaluate_refund(amount, case=_case_from_input(inp))

        if decision.verdict == RefundVerdict.AUTO_ALLOW:
            return HookDecision(allow=True, input=inp, reason=decision.reason)

        if decision.verdict in (
            RefundVerdict.REQUIRE_HITL,
            RefundVerdict.DENY_TIER2,
        ):
            # Redirect only if role may escalate
            esc = can_invoke("escalate_to_human", principal)
            if not esc.allow:
                return HookDecision(
                    allow=False,
                    input=inp,
                    reason=(
                        f"{decision.reason}; cannot escalate "
                        f"(role={principal.role})"
                    ),
                )
            return HookDecision(
                allow=False,
                input=inp,
                reason=decision.reason + " → redirect escalate_to_human",
                redirect_tool="escalate_to_human",
            )

        return HookDecision(allow=False, input=inp, reason=decision.reason)

    if name == "escalate_to_human":
        decision = escalate_allowed(inp.get("reason"))
        if decision.verdict != RefundVerdict.AUTO_ALLOW:
            return HookDecision(allow=False, input=inp, reason=decision.reason)
        return HookDecision(allow=True, input=inp, reason=decision.reason)

    return HookDecision(allow=True, input=inp, reason=authz.reason)


def post_tool_use(name: str, raw: dict[str, Any]) -> dict[str, Any]:
    out = dict(raw)
    out.pop("_debug_trace", None)
    if name == "lookup_order" and isinstance(out.get("line_items"), list):
        items = out["line_items"]
        if len(items) > 5:
            out["line_items"] = items[:5]
            out["line_items_truncated"] = True
    out["post_tool_use"] = True
    out["actor_role"] = get_principal().role
    return out
