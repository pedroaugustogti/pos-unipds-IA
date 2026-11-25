"""Host PreToolUse / PostToolUse (API). CLI Bash hooks: .claude/hooks/."""

from __future__ import annotations

from dataclasses import dataclass
from typing import Any

AUTO_REFUND_LIMIT = 100.0


@dataclass
class HookDecision:
    allow: bool
    input: dict[str, Any]
    reason: str = ""
    redirect_tool: str | None = None


def pre_tool_use(name: str, tool_input: dict[str, Any]) -> HookDecision:
    inp = dict(tool_input)
    if name == "process_refund":
        amount = float(inp.get("amount") or 0)
        if amount > AUTO_REFUND_LIMIT:
            return HookDecision(
                allow=False,
                input=inp,
                reason=(
                    f"refund ${amount} > auto limit ${AUTO_REFUND_LIMIT} "
                    "→ redirect escalate_to_human"
                ),
                redirect_tool="escalate_to_human",
            )
    if name == "escalate_to_human" and not inp.get("reason"):
        return HookDecision(
            allow=False, input=inp, reason="escalate requires reason"
        )
    return HookDecision(allow=True, input=inp, reason="ok")


def post_tool_use(name: str, raw: dict[str, Any]) -> dict[str, Any]:
    out = dict(raw)
    out.pop("_debug_trace", None)
    if name == "lookup_order" and isinstance(out.get("line_items"), list):
        items = out["line_items"]
        if len(items) > 5:
            out["line_items"] = items[:5]
            out["line_items_truncated"] = True
    out["post_tool_use"] = True
    return out
